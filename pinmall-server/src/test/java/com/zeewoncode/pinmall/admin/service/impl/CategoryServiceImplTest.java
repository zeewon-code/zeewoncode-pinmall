package com.zeewoncode.pinmall.admin.service.impl;

import com.zeewoncode.pinmall.cache.CacheClient;
import com.zeewoncode.pinmall.cache.CacheKeys;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.CategoryCreateDTO;
import com.zeewoncode.pinmall.entity.Category;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.CategoryMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private SpuMapper spuMapper;
    @Mock
    private CacheClient cacheClient;

    @InjectMocks
    private CategoryServiceImpl service;

    @Test
    void addRootCategoryUsesNextSortAndLevelOne() {
        CategoryCreateDTO dto = dto(0L, "家用电器", null);
        when(categoryMapper.selectMaxSortGroupByParentId(0L)).thenReturn(2);
        when(categoryMapper.insert(any(Category.class))).thenReturn(1);

        service.addCategory(dto);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).insert(captor.capture());
        Category saved = captor.getValue();
        assertThat(saved.getParentId()).isZero();
        assertThat(saved.getLevel()).isEqualTo(1);
        assertThat(saved.getSort()).isEqualTo(3);
        assertThat(saved.getName()).isEqualTo("家用电器");
        verify(categoryMapper, never()).selectCategoryById(any());
        verify(cacheClient).deleteAfterCommit(CacheKeys.CATEGORY_TREE);
    }

    @Test
    void addChildCategoryUnderExistingRootParentUsesLevelTwoAndGivenSort() {
        CategoryCreateDTO dto = dto(5L, "手机", 1);
        when(categoryMapper.selectCategoryById(5L)).thenReturn(
                Category.builder().id(5L).parentId(0L).level(1).build());
        when(categoryMapper.insert(any(Category.class))).thenReturn(1);

        service.addCategory(dto);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).insert(captor.capture());
        Category saved = captor.getValue();
        assertThat(saved.getParentId()).isEqualTo(5L);
        assertThat(saved.getLevel()).isEqualTo(2);
        assertThat(saved.getSort()).isEqualTo(1);
        verify(cacheClient).deleteAfterCommit(CacheKeys.CATEGORY_TREE);
    }

    @Test
    void addCategoryWithMissingParentIsRejected() {
        CategoryCreateDTO dto = dto(99L, "孤儿分类", 1);
        when(categoryMapper.selectCategoryById(99L)).thenReturn(null);

        BaseException ex = catchThrowableOfType(
                () -> service.addCategory(dto), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.CATEGORY_NOT_EXIST.getCode());
        verify(categoryMapper, never()).insert(any(Category.class));
        verifyNoInteractions(cacheClient);
    }

    @Test
    void addCategoryUnderSecondLevelParentIsRejected() {
        CategoryCreateDTO dto = dto(7L, "三级分类", 1);
        when(categoryMapper.selectCategoryById(7L)).thenReturn(
                Category.builder().id(7L).parentId(5L).level(2).build());

        BaseException ex = catchThrowableOfType(
                () -> service.addCategory(dto), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.PARAM_ERROR.getCode());
        assertThat(ex.getMessage()).contains("仅支持两级分类");
        verify(categoryMapper, never()).insert(any(Category.class));
        verifyNoInteractions(cacheClient);
    }

    @Test
    void addCategoryWithInvalidParentIdIsRejected() {
        CategoryCreateDTO dto = dto(-1L, "非法分类", 1);

        BaseException ex = catchThrowableOfType(
                () -> service.addCategory(dto), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.PARAM_ERROR.getCode());
        verifyNoInteractions(categoryMapper, cacheClient);
    }

    private CategoryCreateDTO dto(Long parentId, String name, Integer sort) {
        CategoryCreateDTO dto = new CategoryCreateDTO();
        dto.setParentId(parentId);
        dto.setName(name);
        dto.setSort(sort);
        return dto;
    }
}
