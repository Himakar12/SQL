package com.example.demo.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.demo.entity.LoginEntity;

@Repository
public interface Loginrepo extends JpaRepository<LoginEntity, Long> {
    Optional<LoginEntity> findByUsername(String username);
}
