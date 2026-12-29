package com.load.dailyledger.mapper;

import com.load.dailyledger.domain.Expenses;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.load.dailyledger.vo.CategoryTotal;
import com.load.dailyledger.vo.DailyAmount;
import com.load.dailyledger.vo.ExpenseView;
import com.load.dailyledger.vo.HourlyActivity;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
* @author cx332
* @description 针对表【expenses(支出流水)】的数据库操作Mapper
* @createDate 2026-11-25 18:15:38
* @Entity com.load.dailyledger.domain.Expenses
*/
public interface ExpensesMapper extends BaseMapper<Expenses> {

    // 今日开销：按分类汇总今天的金额和笔数，金额降序
    @Select("""
            SELECT e.category_id  AS categoryId,
                   c.name         AS name,
                   c.icon         AS icon,
                   SUM(e.amount)  AS totalAmount,
                   COUNT(*)       AS expenseCount
            FROM expenses e
            JOIN categories c ON c.id = e.category_id
            WHERE e.user_id = #{userId}
              AND e.expense_date = #{date}
              AND e.deleted_at IS NULL
            GROUP BY e.category_id, c.name, c.icon
            ORDER BY totalAmount DESC
            """)
    List<CategoryTotal> sumByCategory(@Param("userId") Long userId,
                                      @Param("date") LocalDate date);

    // 按月分页查某用户的流水，按日期倒序；传了 categoryId 就只看这个分类
    @Select("""
            <script>
            SELECT e.id,
                   e.amount,
                   e.category_id  AS categoryId,
                   c.name         AS categoryName,
                   c.icon         AS icon,
                   e.expense_date AS expenseDate,
                   e.note
            FROM expenses e
            JOIN categories c ON c.id = e.category_id
            WHERE e.user_id = #{userId}
              AND e.expense_date >= #{start}
              AND e.expense_date &lt;  #{endExclusive}
              AND e.deleted_at IS NULL
              <if test="categoryId != null">
                AND e.category_id = #{categoryId}
              </if>
            ORDER BY e.expense_date DESC, e.id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<ExpenseView> pageOfMonth(@Param("userId") Long userId,
                                  @Param("start") LocalDate start,
                                  @Param("endExclusive") LocalDate endExclusive,
                                  @Param("categoryId") Long categoryId,
                                  @Param("size") int size,
                                  @Param("offset") long offset);

    // 同一区间的总条数，给分页算总页数用；条件必须和上面的分页 SQL 保持一致
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM expenses
            WHERE user_id = #{userId}
              AND expense_date >= #{start}
              AND expense_date &lt;  #{endExclusive}
              AND deleted_at IS NULL
              <if test="categoryId != null">
                AND category_id = #{categoryId}
              </if>
            </script>
            """)
    long countOfMonth(@Param("userId") Long userId,
                      @Param("start") LocalDate start,
                      @Param("endExclusive") LocalDate endExclusive,
                      @Param("categoryId") Long categoryId);

    // 改一笔：只允许改自己的、没删的；0 行表示不存在/不属于我/已删除
    // 前提：JDBC 默认 useAffectedRows=false，返回的是匹配行数，同值更新也算 1 行
    @Update("""
            UPDATE expenses
            SET amount       = #{amount},
                category_id  = #{categoryId},
                expense_date = #{expenseDate},
                note         = #{note},
                updated_at   = NOW()
            WHERE id = #{id}
              AND user_id = #{userId}
              AND deleted_at IS NULL
            """)
    int updateOwned(@Param("id") Long id,
                    @Param("userId") Long userId,
                    @Param("amount") BigDecimal amount,
                    @Param("categoryId") Long categoryId,
                    @Param("expenseDate") LocalDate expenseDate,
                    @Param("note") String note);

    // 删一笔：软删除，只写 deleted_at，0 行表示不存在/不属于我/已经删过
    @Update("""
            UPDATE expenses
            SET deleted_at = NOW(),
                updated_at = NOW()
            WHERE id = #{id}
              AND user_id = #{userId}
              AND deleted_at IS NULL
            """)
    void softDelete(@Param("id") Long id, @Param("userId") Long userId);

    // 查一条自己的、没删的流水（改完要把最新值返回给前端）
    @Select("""
            SELECT e.id,
                   e.amount,
                   e.category_id  AS categoryId,
                   c.name         AS categoryName,
                   c.icon         AS icon,
                   e.expense_date AS expenseDate,
                   e.note
            FROM expenses e
            JOIN categories c ON c.id = e.category_id
            WHERE e.id = #{id}
              AND e.user_id = #{userId}
              AND e.deleted_at IS NULL
            """)
    ExpenseView findView(@Param("id") Long id, @Param("userId") Long userId);

    // 某个区间内的总金额；没有数据时返回 0 而不是 NULL
    @Select("""
            SELECT COALESCE(SUM(amount), 0)
            FROM expenses
            WHERE user_id = #{userId}
              AND expense_date >= #{start}
              AND expense_date <  #{endExclusive}
              AND deleted_at IS NULL
            """)
    BigDecimal sumInRange(@Param("userId") Long userId,
                          @Param("start") LocalDate start,
                          @Param("endExclusive") LocalDate endExclusive);

    // 管理员概览：全部用户按 created_at 的小时（0~23）统计记账笔数，只出时段、不出金额
    @Select("SELECT HOUR(created_at) AS hour, COUNT(*) AS count FROM expenses WHERE deleted_at IS NULL GROUP BY HOUR(created_at) ORDER BY hour")
    List<HourlyActivity> countByCreatedHour();

    // 某个区间内按分类汇总，金额降序；复用 CategoryTotal（分类名、图标、金额、笔数）
    @Select("""
            SELECT e.category_id  AS categoryId,
                   c.name         AS name,
                   c.icon         AS icon,
                   SUM(e.amount)  AS totalAmount,
                   COUNT(*)       AS expenseCount
            FROM expenses e
            JOIN categories c ON c.id = e.category_id
            WHERE e.user_id = #{userId}
              AND e.expense_date >= #{start}
              AND e.expense_date <  #{endExclusive}
              AND e.deleted_at IS NULL
            GROUP BY e.category_id, c.name, c.icon
            ORDER BY totalAmount DESC
            """)
    List<CategoryTotal> sumByCategoryInRange(@Param("userId") Long userId,
                                             @Param("start") LocalDate start,
                                             @Param("endExclusive") LocalDate endExclusive);


    // 按天汇总：只返回有消费的日期，补齐交给 Java
    @Select("""
    SELECT expense_date AS date, COALESCE(SUM(amount), 0) AS amount
    FROM expenses
    WHERE user_id = #{userId}
      AND expense_date >= #{start}
      AND expense_date < #{endExclusive}
      AND deleted_at IS NULL
    GROUP BY expense_date
    ORDER BY expense_date
    """)
    List<DailyAmount> sumByDayInRange(@Param("userId") Long userId,
                                      @Param("start") LocalDate start,
                                      @Param("endExclusive") LocalDate endExclusive);

    // 最大支出日：并列时取最早，交给 SQL 决定，不要在 Java 里 max()
    @Select("""
    SELECT expense_date AS date, SUM(amount) AS amount
    FROM expenses
    WHERE user_id = #{userId}
      AND expense_date >= #{start}
      AND expense_date < #{endExclusive}
      AND deleted_at IS NULL
    GROUP BY expense_date
    ORDER BY amount DESC, expense_date ASC
    LIMIT 1
    """)
    DailyAmount maxDayInRange(@Param("userId") Long userId,
                              @Param("start") LocalDate start,
                              @Param("endExclusive") LocalDate endExclusive);
}
