package org.example.aispingboot.controller;

import org.example.aispingboot.DTO.response.KnowledgeCategoryResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.service.KnowledgeCategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge/category")
public class KnowledgeCategoryController {
    @Autowired
    private KnowledgeCategoryService knowledgeCategoryService;

    // 查询知识分类树
    @GetMapping("/tree")
    public Result<List<KnowledgeCategoryResponseDTO>> getCategoryTree() {
        return Result.ok(knowledgeCategoryService.getCategoryTree());
    }
}
