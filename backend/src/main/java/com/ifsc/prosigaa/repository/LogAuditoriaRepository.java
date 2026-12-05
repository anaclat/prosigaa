package com.ifsc.prosigaa.repository;

import com.ifsc.prosigaa.model.LogAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LogAuditoriaRepository extends JpaRepository<LogAuditoria, Long> {
    @Query("""
            select log from LogAuditoria log
            where (:usuario is null or lower(log.usuarioEmailOuAnonimo) like lower(concat('%', :usuario, '%')))
              and (:endpoint is null or lower(log.endpoint) like lower(concat('%', :endpoint, '%')))
              and (:status is null or log.statusHttp = :status)
            order by log.dataHora desc
            """)
    List<LogAuditoria> buscar(@Param("usuario") String usuario,
                              @Param("endpoint") String endpoint,
                              @Param("status") Integer status);
}
