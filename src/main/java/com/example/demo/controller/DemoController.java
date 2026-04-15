package com.example.demo.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.ViewPush;
import com.example.demo.entity.DemoEntity;
import com.example.demo.entity.SqlEntity;
import com.example.demo.repo.SqlRepo;
import com.example.demo.service.DemoService;
import com.example.demo.service.ViewService;

@RestController
@RequestMapping("/api")
@CrossOrigin("http://localhost:5173")   // ✅ uncommented
public class DemoController {

    DemoService service;
    ViewService viewService;
    SqlRepo sqlRepo;

    DemoController(DemoService service, ViewService viewService, SqlRepo sqlRepo) {
        this.service = service;
        this.viewService = viewService;
        this.sqlRepo = sqlRepo;
    }

    // ── DemoEntity endpoints ─────────────────────────────────────────────────

    @PostMapping("/post")
    public DemoEntity postLicense(@RequestBody DemoEntity entity) {
        return service.postLicense(entity);
    }

    @GetMapping("/get/{id}")
    public DemoEntity getLicense(@PathVariable Long id) {
        return service.getLicense(id);
    }

    @GetMapping("/getAll")
    public List<DemoEntity> getAllLicense() {
        return service.getAllLicense();
    }

    // ── SqlEntity endpoints ──────────────────────────────────────────────────

    @PostMapping("/sql/connect")
    public SqlEntity saveConnection(@RequestBody SqlEntity entity) {
        return sqlRepo.save(entity);
    }

    // ── View endpoints ───────────────────────────────────────────────────────

    // Fetch all views from external DB
    @GetMapping("/views/fetch/{sqlEntityId}")
    public List<Map<String, String>> fetchViews(@PathVariable Long sqlEntityId) {
        return viewService.fetchAllViews(sqlEntityId);
    }

    // ✅ Push local .sql file to DB — @RequestBody
    @PostMapping("/views/push/{sqlEntityId}")
    public Map<String, Object> pushFileToDb(
            @PathVariable Long sqlEntityId,
            @RequestBody ViewPush request) {
        return viewService.pushFileToDb(sqlEntityId, request);
    }

    // ✅ Create or update a view — @RequestBody
    @PostMapping("/views/sync/{sqlEntityId}")
    public Map<String, Object> syncView(
            @PathVariable Long sqlEntityId,
            @RequestBody ViewPush request) {
        return viewService.syncView(sqlEntityId, request);
    }
}
