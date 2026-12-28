package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.aispingboot.DTO.response.KnowledgeCategoryResponseDTO;
import org.example.aispingboot.entity.KnowledgeCategory;
import org.example.aispingboot.mapper.KnowledgeCategoryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class KnowledgeCategoryService {
    @Autowired
    private KnowledgeCategoryMapper knowledgeCategoryMapper;

    // 查询分类树（只取启用的分类，按 sort_order 升序）
    public List<KnowledgeCategoryResponseDTO> getCategoryTree() {
        LambdaQueryWrapper<KnowledgeCategory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(KnowledgeCategory::getStatus, 1)
                .orderByAsc(KnowledgeCategory::getSortOrder)
                .orderByAsc(KnowledgeCategory::getId);
        List<KnowledgeCategory> categories = knowledgeCategoryMapper.selectList(queryWrapper);

        Map<Long, KnowledgeCategoryResponseDTO> dtoMap = new LinkedHashMap<>();
        for (KnowledgeCategory category : categories) {
            dtoMap.put(category.getId(), convertToDTO(category));
        }

        List<KnowledgeCategoryResponseDTO> roots = new ArrayList<>();
        for (KnowledgeCategory category : categories) {
            KnowledgeCategoryResponseDTO dto = dtoMap.get(category.getId());
            Long parentId = category.getParentId();
            // parent_id 为 0/空 或父分类不存在时作为根节点
            if(parentId == null || parentId == 0 || !dtoMap.containsKey(parentId)) {
                roots.add(dto);
            } else {
                dtoMap.get(parentId).getChildren().add(dto);
            }
        }
        return roots;
    }

    private KnowledgeCategoryResponseDTO convertToDTO(KnowledgeCategory category) {
        KnowledgeCategoryResponseDTO dto = new KnowledgeCategoryResponseDTO();
        dto.setId(category.getId());
        dto.setParentId(category.getParentId());
        dto.setCategoryName(category.getCategoryName());
        dto.setCategoryCode(category.getCategoryCode());
        dto.setDescription(category.getDescription());
        dto.setSortOrder(category.getSortOrder());
        dto.setStatus(category.getStatus());
        return dto;
    }
}
