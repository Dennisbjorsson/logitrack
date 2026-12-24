package com.logitrack.user_service.repository;

import com.logitrack.user_service.entity.Role;
import com.logitrack.user_service.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    @Query("""
            select case when count(usuario) > 0 then true else false end
            from Usuario usuario
            where usuario.email = :email
            """)
    boolean existePorEmail(@Param("email") String email);

    @Query("select usuario from Usuario usuario where usuario.email = :email")
    Optional<Usuario> consultarPorEmail(@Param("email") String email);

    @Query("select usuario from Usuario usuario where usuario.role = :role and usuario.ativo = true")
    List<Usuario> listarAtivosPorRole(@Param("role") Role role);
}
