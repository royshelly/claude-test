package com.example.employee.service;

import com.example.employee.dto.CreateEmployeeRequest;
import com.example.employee.dto.UpdateEmployeeRequest;
import com.example.employee.exception.DuplicateEmployeeException;
import com.example.employee.exception.EmployeeNotFoundException;
import com.example.employee.model.Department;
import com.example.employee.model.Employee;
import com.example.employee.repository.EmployeeRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Optional;

@Service
@Slf4j
public class EmployeeService {

    private final EmployeeRepository repository;
    private final Tracer tracer;
    private final Counter employeesCreated;
    private final Counter employeesDeactivated;

    public EmployeeService(EmployeeRepository repository, Tracer tracer, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.tracer = tracer;
        this.employeesCreated = Counter.builder("employees.created.total")
            .description("Total number of employees created")
            .register(meterRegistry);
        this.employeesDeactivated = Counter.builder("employees.deactivated.total")
            .description("Total number of employees deactivated")
            .register(meterRegistry);
    }

    public Page<Employee> listEmployees(
        int page, int size,
        Department department, Boolean active,
        String search, String sortBy, Sort.Direction direction
    ) {
        Span span = tracer.nextSpan().name("db.employees.list").start();
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            span.tag("db.operation", "find")
                .tag("query.page", String.valueOf(page))
                .tag("query.size", String.valueOf(size));

            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, sortBy));

            Page<Employee> result;
            if (search != null && !search.isBlank()) {
                result = repository.searchEmployees(search, pageable);
            } else if (department != null && active != null) {
                result = repository.findByDepartmentAndActive(department, active, pageable);
            } else if (department != null) {
                result = repository.findByDepartment(department, pageable);
            } else if (active != null) {
                result = repository.findByActive(active, pageable);
            } else {
                result = repository.findAll(pageable);
            }

            span.tag("result.total", String.valueOf(result.getTotalElements()));
            return result;
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    public Employee getEmployee(String employeeId) {
        Span span = tracer.nextSpan().name("db.employees.findOne").start();
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            span.tag("employee.id", employeeId);
            return repository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    public Employee createEmployee(CreateEmployeeRequest req) {
        Span span = tracer.nextSpan().name("db.employees.create").start();
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            span.tag("employee.id", req.getEmployeeId());

            if (repository.existsByEmployeeId(req.getEmployeeId())) {
                throw new DuplicateEmployeeException("employeeId", req.getEmployeeId());
            }
            if (repository.existsByEmail(req.getEmail())) {
                throw new DuplicateEmployeeException("email", req.getEmail());
            }

            Employee employee = Employee.builder()
                .employeeId(req.getEmployeeId())
                .firstName(req.getFirstName())
                .lastName(req.getLastName())
                .email(req.getEmail().toLowerCase())
                .department(req.getDepartment())
                .role(req.getRole())
                .salary(req.getSalary())
                .startDate(Optional.ofNullable(req.getStartDate()).orElse(LocalDate.now()))
                .managerId(req.getManagerId())
                .location(req.getLocation())
                .metadata(Optional.ofNullable(req.getMetadata()).orElseGet(HashMap::new))
                .build();

            Employee saved = repository.save(employee);
            employeesCreated.increment();
            log.info("Employee created: {}", saved.getEmployeeId());
            return saved;
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    public Employee updateEmployee(String employeeId, UpdateEmployeeRequest req) {
        Span span = tracer.nextSpan().name("db.employees.update").start();
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            span.tag("employee.id", employeeId);

            Employee employee = repository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

            if (req.getFirstName()  != null) employee.setFirstName(req.getFirstName());
            if (req.getLastName()   != null) employee.setLastName(req.getLastName());
            if (req.getEmail()      != null) employee.setEmail(req.getEmail().toLowerCase());
            if (req.getDepartment() != null) employee.setDepartment(req.getDepartment());
            if (req.getRole()       != null) employee.setRole(req.getRole());
            if (req.getSalary()     != null) employee.setSalary(req.getSalary());
            if (req.getActive()     != null) employee.setActive(req.getActive());
            if (req.getManagerId()  != null) employee.setManagerId(req.getManagerId());
            if (req.getLocation()   != null) employee.setLocation(req.getLocation());
            if (req.getMetadata()   != null) employee.setMetadata(req.getMetadata());

            Employee updated = repository.save(employee);
            log.info("Employee updated: {}", updated.getEmployeeId());
            return updated;
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    public void deactivateEmployee(String employeeId) {
        Span span = tracer.nextSpan().name("db.employees.deactivate").start();
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            span.tag("employee.id", employeeId);

            Employee employee = repository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

            employee.setActive(false);
            repository.save(employee);
            employeesDeactivated.increment();
            log.info("Employee deactivated: {}", employeeId);
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }
}
