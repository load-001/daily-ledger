package com.load.dailyledger.mapper;

import com.load.dailyledger.domain.Categories;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
* @author cx332
* @description 针对表【categories(支出分类)】的数据库操作Mapper
* @createDate 2026-11-25 18:15:38
* @Entity com.load.dailyledger.domain.Categories
*/
@Mapper
public interface CategoriesMapper extends BaseMapper<Categories> {

    // 按 id 查分类，只允许系统公共分类(user_id=0)和当前用户自己的分类
    @Select("""
            SELECT id, name, icon
            FROM categories
            WHERE id = #{categoryId}
              AND (user_id = 0 OR user_id = #{userId})
            """)
    Categories findOwned(@Param("categoryId") Long categoryId, @Param("userId") Long userId);
}
