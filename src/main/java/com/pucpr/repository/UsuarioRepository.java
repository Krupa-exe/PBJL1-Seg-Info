package com.pucpr.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pucpr.model.Usuario;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UsuarioRepository {
    private final String FILE_PATH = "usuarios.json";
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Busca um usuário pelo e-mail dentro do arquivo JSON.
     * A comparação é case-insensitive.
     */
    public Optional<Usuario> findByEmail(String email) {
        return findAll().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    /**
     * Retorna todos os usuários cadastrados no arquivo JSON.
     * Se o arquivo não existir, retorna lista vazia.
     */
    public List<Usuario> findAll() {
        File file = new File(FILE_PATH);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            return mapper.readValue(file, new TypeReference<List<Usuario>>() {});
        } catch (IOException e) {
            System.err.println("Erro ao ler usuarios.json: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Salva um novo usuário no arquivo JSON.
     * Verifica unicidade de e-mail antes de persistir.
     */
    public void save(Usuario usuario) throws IOException {
        List<Usuario> usuarios = findAll();

        // Verifica unicidade de e-mail (case-insensitive)
        boolean emailExiste = usuarios.stream()
                .anyMatch(u -> u.getEmail().equalsIgnoreCase(usuario.getEmail()));

        if (emailExiste) {
            throw new IllegalArgumentException("E-mail já cadastrado.");
        }

        usuarios.add(usuario);
        mapper.writerWithDefaultPrettyPrinter().writeValue(new File(FILE_PATH), usuarios);
    }
}
