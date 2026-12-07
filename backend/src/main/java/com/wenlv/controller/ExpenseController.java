package com.wenlv.controller;

import com.wenlv.common.Result;
import com.wenlv.module.trip.entity.Expense;
import com.wenlv.module.trip.service.ExpenseService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public Result<Expense> add(@RequestBody Expense expense) {
        return Result.ok(expenseService.addExpense(expense));
    }

    @GetMapping
    public Result<List<Expense>> list(
            @RequestParam(required = false) Long tripId,
            @RequestParam(required = false) String payer,
            @RequestParam(required = false) String category) {
        return Result.ok(expenseService.listExpenses(tripId, payer, category));
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam Long tripId) {
        return Result.ok(expenseService.getSummary(tripId));
    }

    @GetMapping("/settlements")
    public Result<List<Map<String, Object>>> settlements(@RequestParam Long tripId) {
        return Result.ok(expenseService.getSettlements(tripId));
    }

    @PutMapping("/{id}")
    public Result<Expense> update(@PathVariable Long id, @RequestBody Expense expense) {
        return Result.ok(expenseService.update(id, expense));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        expenseService.delete(id);
        return Result.ok(null);
    }

    @DeleteMapping("/reset")
    public Result<Void> reset(@RequestParam Long tripId) {
        expenseService.deleteByTripId(tripId);
        return Result.ok(null);
    }
}
