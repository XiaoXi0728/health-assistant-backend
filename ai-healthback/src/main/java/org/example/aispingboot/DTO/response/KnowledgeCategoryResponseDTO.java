package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 知识分类树节点响应
 */
@Data
public class KnowledgeCategoryResponseDTO {
    // 分类ID
    private Long id;

    // 父分类ID
    private Long parentId;

    // 分类名称
    private String categoryName;

    // 分类编码
    private String categoryCode;

    // 描述
    private String description;

    // 排序
    private Integer sortOrder;

    // 状态
    private Integer status;

    // 子分类
    private List<KnowledgeCategoryResponseDTO> children = new ArrayList<>();
}
