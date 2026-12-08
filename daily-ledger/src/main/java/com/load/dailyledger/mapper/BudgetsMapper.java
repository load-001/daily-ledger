package com.load.dailyledger.mapper;

import com.load.dailyledger.domain.Budgets;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
* @author cx332
* @description 针对表【budgets(月度预算)】的数据库操作Mapper
* @createDate 2026-11-25 18:15:38
* @Entity com.load.dailyledger.domain.Budgets
*/
public interface BudgetsMapper extends BaseMapper<Budgets> {
    // 有就改、没有就插：靠 uk_budgets_user_month 判重，不要先查再写
    @Insert("""
            INSERT INTO budgets (user_id, budget_month, amount, created_at, updated_at)
            VALUES (#{userId}, #{month}, #{amount}, NOW(), NOW())
            ON DUPLICATE KEY UPDATE amount = #{amount}, updated_at = NOW()
            """)
    int upsert(@Param("userId") Long userId,
               @Param("month") LocalDate month,
               @Param("amount") BigDecimal amount);

    // 查某月预算；没设置过返回 null
    @Select("""
            SELECT amount
            FROM budgets
            WHERE user_id = #{userId}
              AND budget_month = #{month}
            """)
    BigDecimal findAmount(@Param("userId") Long userId, @Param("month") LocalDate month);
}




