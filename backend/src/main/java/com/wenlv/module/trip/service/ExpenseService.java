package com.wenlv.module.trip.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.common.BusinessException;
import com.wenlv.module.trip.entity.Expense;
import com.wenlv.module.trip.mapper.ExpenseMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final ExpenseMapper expenseMapper;

    public ExpenseService(ExpenseMapper expenseMapper) {
        this.expenseMapper = expenseMapper;
    }

    /** 添加消费记录 */
    public Expense addExpense(Expense expense) {
        if (expense.getTitle() == null || expense.getTitle().isBlank())
            throw new BusinessException(400, "消费标题不能为空");
        if (expense.getAmount() == null || expense.getAmount().compareTo(BigDecimal.ZERO) <= 0)
            throw new BusinessException(400, "金额必须大于0");
        if (expense.getPayer() == null) throw new BusinessException(400, "付款人不能为空");
        if (expense.getPayDate() == null) expense.setPayDate(java.time.LocalDate.now());
        if (expense.getCategory() == null) expense.setCategory("other");
        if (expense.getSplitType() == null) expense.setSplitType("aa");
        if (expense.getCurrency() == null) expense.setCurrency("CNY");
        expense.setDeleted(0);
        expenseMapper.insert(expense);
        return expense;
    }

    /** 查询消费记录 */
    public List<Expense> listExpenses(Long tripId, String payer, String category) {
        LambdaQueryWrapper<Expense> wrapper = new LambdaQueryWrapper<>();
        if (tripId != null) wrapper.eq(Expense::getTripId, tripId);
        if (payer != null) wrapper.eq(Expense::getPayer, payer);
        if (category != null) wrapper.eq(Expense::getCategory, category);
        wrapper.orderByDesc(Expense::getPayDate);
        return expenseMapper.selectList(wrapper);
    }

    /** 账单统计：总览+分类统计+人均 */
    public Map<String, Object> getSummary(Long tripId) {
        List<Expense> expenses = listExpenses(tripId, null, null);

        BigDecimal total = expenses.stream().map(Expense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        // 分类统计
        Map<String, BigDecimal> byCategory = expenses.stream()
                .collect(Collectors.groupingBy(Expense::getCategory,
                        Collectors.reducing(BigDecimal.ZERO, Expense::getAmount, BigDecimal::add)));

        // 每人付款统计
        Map<String, BigDecimal> byPayer = expenses.stream()
                .collect(Collectors.groupingBy(Expense::getPayer,
                        Collectors.reducing(BigDecimal.ZERO, Expense::getAmount, BigDecimal::add)));

        // 参与人列表
        Set<String> participants = new TreeSet<>();
        for (Expense e : expenses) {
            participants.add(e.getPayer());
            if (e.getParticipants() != null && !e.getParticipants().isBlank()) {
                participants.addAll(Arrays.asList(e.getParticipants().split(",")));
            }
        }

        // 人均消费
        int personCount = Math.max(participants.size(), 1);
        BigDecimal perPerson = total.divide(BigDecimal.valueOf(personCount), 2, RoundingMode.HALF_UP);

        // AA结算：每人应付 vs 每人实付
        Map<String, BigDecimal> balance = new LinkedHashMap<>();
        for (String p : participants) {
            BigDecimal paid = byPayer.getOrDefault(p, BigDecimal.ZERO);
            BigDecimal shouldPay = perPerson;
            balance.put(p, paid.subtract(shouldPay));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("personCount", personCount);
        result.put("perPerson", perPerson);
        result.put("byCategory", byCategory);
        result.put("byPayer", byPayer);
        result.put("participants", participants);
        result.put("balance", balance);
        result.put("expenseCount", expenses.size());
        return result;
    }

    /** 生成结算建议（谁给谁多少钱） */
    public List<Map<String, Object>> getSettlements(Long tripId) {
        Map<String, Object> summary = getSummary(tripId);
        @SuppressWarnings("unchecked")
        Map<String, BigDecimal> balance = (Map<String, BigDecimal>) summary.get("balance");

        // 分为欠款方（balance<0）和收款方（balance>0）
        List<Map.Entry<String, BigDecimal>> debtors = balance.entrySet().stream()
                .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) < 0)
                .sorted(Comparator.comparing(Map.Entry::getValue))
                .collect(Collectors.toList());
        List<Map.Entry<String, BigDecimal>> creditors = balance.entrySet().stream()
                .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) > 0)
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .collect(Collectors.toList());

        List<Map<String, Object>> settlements = new ArrayList<>();
        int di = 0, ci = 0;
        while (di < debtors.size() && ci < creditors.size()) {
            var debtor = debtors.get(di);
            var creditor = creditors.get(ci);
            BigDecimal amount = debtor.getValue().negate().min(creditor.getValue());

            Map<String, Object> s = new LinkedHashMap<>();
            s.put("from", debtor.getKey());
            s.put("to", creditor.getKey());
            s.put("amount", amount);
            settlements.add(s);

            BigDecimal newDebtor = debtor.getValue().add(amount);
            BigDecimal newCreditor = creditor.getValue().subtract(amount);
            debtor.setValue(newDebtor);
            creditor.setValue(newCreditor);

            if (newDebtor.compareTo(BigDecimal.ZERO) >= 0) di++;
            if (newCreditor.compareTo(BigDecimal.ZERO) <= 0) ci++;
        }
        return settlements;
    }

    /** 删除消费记录 */
    public void delete(Long id) {
        expenseMapper.deleteById(id);
    }

    /** 重置账单：清空某行程的全部消费记录 */
    public void deleteByTripId(Long tripId) {
        LambdaQueryWrapper<Expense> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Expense::getTripId, tripId);
        expenseMapper.delete(wrapper);
    }

    /** 更新消费记录 */
    public Expense update(Long id, Expense expense) {
        Expense existing = expenseMapper.selectById(id);
        if (existing == null) throw new BusinessException(404, "记录不存在");
        expense.setId(id);
        expenseMapper.updateById(expense);
        return expenseMapper.selectById(id);
    }
}
