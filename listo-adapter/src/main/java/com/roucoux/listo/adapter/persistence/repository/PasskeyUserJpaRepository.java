package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.PasskeyUserEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasskeyUserJpaRepository extends JpaRepository<PasskeyUserEntity, String> {

    Optional<PasskeyUserEntity> findByName(String name);
}
