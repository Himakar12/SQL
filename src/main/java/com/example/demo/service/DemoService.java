package com.example.demo.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.entity.DemoEntity;
import com.example.demo.repo.DemoRepo;
@Service
public class DemoService {
	DemoRepo repo;
	DemoService(DemoRepo repo){
		this.repo = repo;
	}
	public DemoEntity getLicense(Long id) {
		return repo.findById(id).orElseThrow(()->new RuntimeException("class not fpound"));
	}

	public DemoEntity postLicense(DemoEntity entity) {
		return repo.save(entity);
	}
	public List<DemoEntity> getAllLicense() {
		return repo.findAll();
	}
	

}
