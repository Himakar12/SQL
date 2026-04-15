package com.example.demo.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
//import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.ProcedurePush;
import com.example.demo.service.ProcedureService;

@RestController
@RequestMapping("/api/procedures")
@CrossOrigin("http://localhost:5173")   // ✅ uncommented
public class ProcedureController {

    ProcedureService procedureService;
    ProcedurePush procedurepush;
    ProcedureController(ProcedureService procedureService) {
        this.procedureService = procedureService;
    }

    // Fetch all procedures + generate .sql files
    @GetMapping("/fetch/{sqlEntityId}")
    public List<Map<String, String>> fetchProcedures(@PathVariable Long sqlEntityId) {
        return procedureService.fetchAllProcedures(sqlEntityId);
    }

    // Create or update a procedure
    @PostMapping("/sync/{sqlEntityId}")
    public Map<String, Object> syncProcedure(
            @PathVariable Long sqlEntityId,
            @RequestBody ProcedurePush request) {       // ✅ @RequestBody
        return procedureService.syncProcedure(
            sqlEntityId,
            request.getProcedureName(),
            request.getProcedureSql()
        );
    }

    // ✅ Push local .sql file changes to DB
    @PostMapping("/push/{sqlEntityId}")
    public Map<String, Object> pushFileToDb(
            @PathVariable Long sqlEntityId,
            @RequestBody  ProcedurePush pushentity) {
        return procedureService.pushFileToDb(sqlEntityId, pushentity);
    }
}