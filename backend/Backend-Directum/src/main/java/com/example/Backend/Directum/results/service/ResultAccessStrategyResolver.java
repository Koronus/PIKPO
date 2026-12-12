package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Resolver стратегии по роли. Для сотрудника доступ к агрегированным результатам закрыт.
 */
@Component
public class ResultAccessStrategyResolver {

    private final List<ResultAccessStrategy> strategies;

    public ResultAccessStrategyResolver(EmployeeDirectory employeeDirectory) {
        this.strategies = List.of(
                new HrResultAccessStrategy(),
                new ManagerResultAccessStrategy(employeeDirectory)
        );
    }

    public ResultAccessStrategy resolve(AuthenticatedUser actor) {
        return strategies.stream()
                .filter(strategy -> strategy.supports(actor.role()))
                .findFirst()
                .orElseThrow(() -> ApiException.forbidden(
                        "Просмотр агрегированных результатов доступен HR и руководителям"));
    }
}
