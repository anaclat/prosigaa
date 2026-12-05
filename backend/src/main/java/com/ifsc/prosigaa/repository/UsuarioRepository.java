package com.ifsc.prosigaa.repository;

import com.ifsc.prosigaa.enums.TipoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    Optional<Usuario> findByOauthProviderAndOauthSubject(String oauthProvider, String oauthSubject);
    long countByTipo(TipoUsuario tipo);
}
