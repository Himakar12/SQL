package com.example.demo.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.demo.entity.ViewEntity;

@Repository
public interface ViewRepo extends JpaRepository<ViewEntity,Long> {
	List<ViewEntity> findByJdbcUrlAndUsername(String jdbcUrl, String username);
    Optional<ViewEntity> findByJdbcUrlAndUsernameAndViewName(String jdbcUrl, String username, String viewName);

}
