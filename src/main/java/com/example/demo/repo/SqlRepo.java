package com.example.demo.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.demo.entity.SqlEntity;

@Repository
public interface SqlRepo extends JpaRepository<SqlEntity,Long> {
	Optional<SqlEntity> findByJdbcUrlAndUsername(String jdbcUrl, String username);
}
