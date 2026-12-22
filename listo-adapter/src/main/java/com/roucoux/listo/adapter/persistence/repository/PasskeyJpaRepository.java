package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.PasskeyEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasskeyJpaRepository extends JpaRepository<PasskeyEntity, String> {

    @Query("""
            select p from PasskeyEntity p, PasskeyUserEntity u
            where u.id = p.userEntityUserId and u.name = :username
            order by p.created, p.credentialId
            """)
    List<PasskeyEntity> findByUsername(@Param("username") String username);
}
