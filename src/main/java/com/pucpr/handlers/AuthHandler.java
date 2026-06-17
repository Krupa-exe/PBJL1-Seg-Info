package com.pucpr.handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pucpr.model.Usuario;
import com.pucpr.repository.UsuarioRepository;
import com.pucpr.service.JwtService;
import com.sun.net.httpserver.HttpExchange;
import org.mindrot.jbcrypt.BCrypt;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Optional;

/**
 * Gerencia as requisições de autenticação: /api/auth/login e /api/auth/register.
 */
public class AuthHandler {
    private final UsuarioRepository repository;
    private final JwtService jwtService;
    private final ObjectMapper mapper = new ObjectMapper();

    public AuthHandler(UsuarioRepository repository, JwtService jwtService) {
        this.repository = repository;
        this.jwtService = jwtService;
    }

    // ─── Utilidades HTTP ────────────────────────────────────────────────────────

    /** Adiciona headers CORS e Content-Type em todas as respostas. */
    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
    }

    /** Lê o corpo da requisição como String. */
    private String readBody(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        return new String(is.readAllBytes());
    }

    /** Envia uma resposta JSON com o código HTTP informado. */
    private void sendJson(HttpExchange exchange, int statusCode, String jsonBody) throws IOException {
        byte[] bytes = jsonBody.getBytes("UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // ─── Handlers ───────────────────────────────────────────────────────────────

    /**
     * POST /api/auth/login
     * Valida credenciais e retorna um JWT em caso de sucesso.
     */
    public void handleLogin(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);

        // Preflight CORS
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!"POST".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }

        try {
            // 1. Extrair e converter o JSON do body
            String body = readBody(exchange);
            Map<?, ?> dados = mapper.readValue(body, Map.class);
            String email = (String) dados.get("email");
            String senhaInformada = (String) dados.get("senha");

            if (email == null || senhaInformada == null) {
                sendJson(exchange, 400, "{\"erro\": \"E-mail e senha são obrigatórios.\"}");
                return;
            }

            // 2. Buscar o usuário pelo e-mail
            Optional<Usuario> usuarioOpt = repository.findByEmail(email);

            // 3. Regra de Ouro: mensagem genérica para não revelar qual campo está errado
            //    (evita ataque de Enumeração de Usuários)
            if (usuarioOpt.isEmpty()) {
                sendJson(exchange, 401, "{\"erro\": \"E-mail ou senha inválidos.\"}");
                return;
            }

            Usuario usuario = usuarioOpt.get();

            // 4. Verificar senha com BCrypt — NUNCA com .equals()
            if (!BCrypt.checkpw(senhaInformada, usuario.getSenhaHash())) {
                sendJson(exchange, 401, "{\"erro\": \"E-mail ou senha inválidos.\"}");
                return;
            }

            // 5. Gerar e retornar o token JWT
            String token = jwtService.generateToken(usuario);
            String resposta = String.format(
                "{\"token\": \"%s\", \"nome\": \"%s\", \"role\": \"%s\"}",
                token, usuario.getNome(), usuario.getRole()
            );
            sendJson(exchange, 200, resposta);

        } catch (Exception e) {
            System.err.println("Erro no login: " + e.getMessage());
            sendJson(exchange, 500, "{\"erro\": \"Erro interno no servidor.\"}");
        }
    }

    /**
     * POST /api/auth/register
     * Cadastra um novo usuário com senha hasheada via BCrypt.
     */
    public void handleRegister(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);

        // Preflight CORS
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!"POST".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }

        try {
            // 1. Extrair e converter o JSON do body
            String body = readBody(exchange);
            Map<?, ?> dados = mapper.readValue(body, Map.class);
            String nome = (String) dados.get("nome");
            String email = (String) dados.get("email");
            String senhaPura = (String) dados.get("senha");
            String role = dados.get("role") != null ? (String) dados.get("role") : "PACIENTE";

            if (nome == null || email == null || senhaPura == null) {
                sendJson(exchange, 400, "{\"erro\": \"Nome, e-mail e senha são obrigatórios.\"}");
                return;
            }

            // 2. Verificar se o e-mail já está cadastrado
            if (repository.findByEmail(email).isPresent()) {
                sendJson(exchange, 400, "{\"erro\": \"E-mail já cadastrado.\"}");
                return;
            }

            // 3. Gerar hash da senha com BCrypt (fator de custo 12)
            //    NUNCA armazenar senha em texto claro.
            String senhaHash = BCrypt.hashpw(senhaPura, BCrypt.gensalt(12));

            // 4. Persistir o novo usuário com a senha HASHEADA
            Usuario novoUsuario = new Usuario(nome, email, senhaHash, role);
            repository.save(novoUsuario);

            // 5. Retornar 201 Created
            sendJson(exchange, 201, "{\"mensagem\": \"Usuário cadastrado com sucesso.\"}");

        } catch (Exception e) {
            System.err.println("Erro no cadastro: " + e.getMessage());
            sendJson(exchange, 500, "{\"erro\": \"Erro interno no servidor.\"}");
        }
    }
}
