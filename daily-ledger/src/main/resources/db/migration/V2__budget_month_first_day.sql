-- V2: 预算月份只能是当月 1 号，防止同一月出现两行
ALTER TABLE `budgets`
  ADD CONSTRAINT `chk_budgets_month_first_day` CHECK (DAY(`budget_month`) = 1);
