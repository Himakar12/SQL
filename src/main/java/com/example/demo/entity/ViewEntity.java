package com.example.demo.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data

@Table(name = "view_metadata")
public class ViewEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String jdbcUrl;
    private String username;

    @Column(length = 1000)
    private String viewName;

    @Column(columnDefinition = "TEXT")
    private String viewSql;       // the SQL command of the view

    private String status;        // "CREATED" or "UPDATED" or "FETCHED"

    private LocalDateTime lastSync;
}
