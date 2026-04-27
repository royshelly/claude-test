package com.example.employee.repository;

import com.example.employee.model.Department;
import com.example.employee.model.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.Optional;

public interface EmployeeRepository extends MongoRepository<Employee, String> {

    Optional<Employee> findByEmployeeId(String employeeId);

    boolean existsByEmployeeId(String employeeId);

    boolean existsByEmail(String email);

    Page<Employee> findByActive(boolean active, Pageable pageable);

    Page<Employee> findByDepartment(Department department, Pageable pageable);

    Page<Employee> findByDepartmentAndActive(Department department, boolean active, Pageable pageable);

    @Query("""
        { $or: [
          { firstName:  { $regex: ?0, $options: 'i' } },
          { lastName:   { $regex: ?0, $options: 'i' } },
          { email:      { $regex: ?0, $options: 'i' } },
          { employeeId: { $regex: ?0, $options: 'i' } }
        ] }
        """)
    Page<Employee> searchEmployees(String term, Pageable pageable);
}
