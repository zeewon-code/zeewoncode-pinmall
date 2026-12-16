package com.zeewoncode.pinmall.admin.service.impl;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.CategoryCreateDTO;
import com.zeewoncode.pinmall.dto.CategoryUpdateDTO;
import com.zeewoncode.pinmall.entity.Category;
import com.zeewoncode.pinmall.admin.service.CategoryService;
import com.zeewoncode.pinmall.mapper.CategoryMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.mapper.po.CategoryTreeRows;
import com.zeewoncode.pinmall.vo.CategoryAdminNode;
import com.zeewoncode.pinmall.cache.CacheKeys;
import com.zeewoncode.pinmall.cache.CacheClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 平台分类管理业务实现
 */
@Service
public class CategoryServiceImpl implements CategoryService {

    /** 分类数据访问 */
    @Autowired
    private CategoryMapper categoryMapper;
    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 缓存客户端 */
    @Autowired
    private CacheClient cacheClient;

    /**
     * 获取分类树
     * @return
     */
    @Override
    public List<CategoryAdminNode> getCategoryTree() {
        List<CategoryTreeRows> rows = categoryMapper.selectCategoryTreeRows();
        Map<Long, CategoryAdminNode> nodeMap = rows.stream().collect(Collectors.toMap(CategoryTreeRows::getId, r -> {
            CategoryAdminNode node = new CategoryAdminNode();
            node.setId(r.getId());
            node.setName(r.getName());
            node.setLevel(r.getLevel());
            node.setSort(r.getSort());
            node.setSpuCount(r.getSpuCount());
            node.setChildren(new ArrayList<>());
            return node;
        }));
        // 父节点
        List<CategoryAdminNode> roots = new ArrayList<>();
        for (CategoryTreeRows r : rows) {
            CategoryAdminNode node = nodeMap.get(r.getId());
            if (r.getParentId() == 0) roots.add(node);
            else nodeMap.get(r.getParentId()).getChildren().add(node);
        }
        // 计算父节点的分类的商品数量
        roots.forEach(root -> root.setSpuCount(root.getSpuCount()
                + root.getChildren().stream().mapToInt(CategoryAdminNode::getSpuCount).sum()));
        return roots;
    }

    /**
     * 新增分类
     * @param dto
     */
    @Override
    public void addCategory(CategoryCreateDTO dto) {
        Category category = new Category();
        category.setName(dto.getName());
        category.setParentId(dto.getParentId());
        if (dto.getSort() == null) {
            // 前端没传sort，默认是当前分类的sort的最大值+1
            Integer maxSort = categoryMapper.selectMaxSortGroupByParentId(dto.getParentId());
            if (maxSort == null) category.setSort(1);
            else category.setSort(maxSort + 1);
        } else {
            category.setSort(dto.getSort());
        }
        category.setLevel(dto.getParentId() == 0 ? 1 : 2);
        category.setCreatedAt(LocalDateTime.now());
        if (categoryMapper.insert(category) == 0) {
            throw new BaseException(ErrorCode.CATEGORY_CREATE_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.CATEGORY_TREE);
    }

    /**
     * 修改分类（改名/排序）
     * @param id
     * @param dto
     */
    @Override
    public void updateCategory(Long id, CategoryUpdateDTO dto) {
        Category category = new Category();
        category.setId(id);
        category.setName(dto.getName());
        category.setSort(dto.getSort());
        if (categoryMapper.update(category) == 0) {
            throw new BaseException(ErrorCode.CATEGORY_UPDATE_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.CATEGORY_TREE);
    }

    /**
     * 删除分类（有子类或挂商品则冲突）
     * @param id
     */
    @Override
    public void delete(Long id) {
        // 查询是否有子类
        if (categoryMapper.selectIsParentIdById(id) > 0) {
            throw new BaseException(ErrorCode.CATEGORY_HAVE_SON);
        }
        // 查询该分类是否有挂商品
        if (spuMapper.selectSpuCountByCategoryId(id) > 0) {
            throw new BaseException(ErrorCode.CATEGORY_HAVE_SPU);
        }
        if (categoryMapper.delete(id) == 0) {
            throw new BaseException(ErrorCode.CATEGORY_DELETE_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.CATEGORY_TREE);
    }
}
