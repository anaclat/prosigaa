package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.enums.TipoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import com.ifsc.prosigaa.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String nome;
    private final String senha;

    public AdminBootstrap(
            UsuarioRepository usuarios,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String email,
            @Value("${app.admin.name:Administrador}") String nome,
            @Value("${app.admin.password:}") String senha) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.nome = nome;
        this.senha = senha;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() && senha.isBlank()) return;
        if (email.isBlank() || senha.length() < 8) {
            throw new IllegalStateException("Configure APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD (mínimo 8 caracteres).");
        }

        Usuario admin = usuarios.findByEmail(email).orElseGet(() ->
                usuarios.save(new Usuario(nome, email, passwordEncoder.encode(senha), TipoUsuario.ADMIN)));
        if (admin.getTipo() != TipoUsuario.ADMIN) {
            admin.atualizarTipo(TipoUsuario.ADMIN);
            usuarios.save(admin);
        }
    }
}
