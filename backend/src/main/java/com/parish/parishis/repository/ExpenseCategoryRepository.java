package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, Integer> {
    List<ExpenseCategory> findAllByOrderByCategoryName();

    Optional<ExpenseCategory> findByCategoryNameIgnoreCase(String name);
}
