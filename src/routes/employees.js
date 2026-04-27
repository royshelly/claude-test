'use strict';

const express = require('express');
const { trace, SpanStatusCode } = require('@opentelemetry/api');
const Employee = require('../models/employee');
const { AppError } = require('../middleware/errorHandler');
const validate = require('../middleware/validate');
const { createEmployeeSchema, updateEmployeeSchema, listEmployeesSchema } = require('../validators/employee.validator');
const { dbOperationDuration, employeeCount } = require('../utils/metrics');
const logger = require('../utils/logger');

const router = express.Router();
const tracer = trace.getTracer('employee-service');

async function withSpan(name, attributes, fn) {
  return tracer.startActiveSpan(name, { attributes }, async (span) => {
    const start = Date.now();
    try {
      const result = await fn(span);
      span.setStatus({ code: SpanStatusCode.OK });
      return result;
    } catch (err) {
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message });
      span.recordException(err);
      throw err;
    } finally {
      dbOperationDuration.record(Date.now() - start, { operation: name });
      span.end();
    }
  });
}

// GET /employees
router.get('/', validate(listEmployeesSchema, 'query'), async (req, res, next) => {
  try {
    const { page, limit, department, isActive, search, sortBy, sortOrder } = req.query;

    const result = await withSpan('db.employees.list', { 'db.operation': 'find' }, async (span) => {
      const filter = {};
      if (department) filter.department = department;
      if (isActive !== undefined) filter.isActive = isActive;
      if (search) {
        filter.$or = [
          { firstName: new RegExp(search, 'i') },
          { lastName: new RegExp(search, 'i') },
          { email: new RegExp(search, 'i') },
          { employeeId: new RegExp(search, 'i') },
        ];
      }

      const skip = (page - 1) * limit;
      const sort = { [sortBy]: sortOrder === 'asc' ? 1 : -1 };

      span.setAttribute('db.filter', JSON.stringify(filter));
      span.setAttribute('db.page', page);
      span.setAttribute('db.limit', limit);

      const [employees, total] = await Promise.all([
        Employee.find(filter).sort(sort).skip(skip).limit(limit).lean(),
        Employee.countDocuments(filter),
      ]);

      return { employees, total };
    });

    res.json({
      success: true,
      data: result.employees,
      pagination: {
        page,
        limit,
        total: result.total,
        totalPages: Math.ceil(result.total / limit),
      },
    });
  } catch (err) {
    next(err);
  }
});

// GET /employees/:employeeId
router.get('/:employeeId', async (req, res, next) => {
  try {
    const { employeeId } = req.params;

    const employee = await withSpan('db.employees.findOne', { 'db.operation': 'findOne', 'employee.id': employeeId }, async () => {
      return Employee.findOne({ employeeId }).lean();
    });

    if (!employee) {
      throw new AppError(`Employee ${employeeId} not found`, 404, 'EMPLOYEE_NOT_FOUND');
    }

    res.json({ success: true, data: employee });
  } catch (err) {
    next(err);
  }
});

// POST /employees
router.post('/', validate(createEmployeeSchema), async (req, res, next) => {
  try {
    const employee = await withSpan('db.employees.create', { 'db.operation': 'insert' }, async (span) => {
      const doc = new Employee(req.body);
      await doc.save();
      span.setAttribute('employee.id', doc.employeeId);
      return doc;
    });

    employeeCount.add(1, { department: employee.department });
    logger.info('Employee created', { requestId: req.id, employeeId: employee.employeeId });

    res.status(201).json({ success: true, data: employee.toJSON() });
  } catch (err) {
    next(err);
  }
});

// PATCH /employees/:employeeId
router.patch('/:employeeId', validate(updateEmployeeSchema), async (req, res, next) => {
  try {
    const { employeeId } = req.params;

    const employee = await withSpan('db.employees.update', { 'db.operation': 'update', 'employee.id': employeeId }, async (span) => {
      const updated = await Employee.findOneAndUpdate(
        { employeeId },
        { $set: req.body },
        { new: true, runValidators: true }
      ).lean();
      span.setAttribute('db.matched', updated ? 1 : 0);
      return updated;
    });

    if (!employee) {
      throw new AppError(`Employee ${employeeId} not found`, 404, 'EMPLOYEE_NOT_FOUND');
    }

    logger.info('Employee updated', { requestId: req.id, employeeId });

    res.json({ success: true, data: employee });
  } catch (err) {
    next(err);
  }
});

// DELETE /employees/:employeeId (soft delete)
router.delete('/:employeeId', async (req, res, next) => {
  try {
    const { employeeId } = req.params;

    const employee = await withSpan('db.employees.delete', { 'db.operation': 'update', 'employee.id': employeeId }, async () => {
      return Employee.findOneAndUpdate({ employeeId }, { $set: { isActive: false } }, { new: true }).lean();
    });

    if (!employee) {
      throw new AppError(`Employee ${employeeId} not found`, 404, 'EMPLOYEE_NOT_FOUND');
    }

    employeeCount.add(-1, { department: employee.department });
    logger.info('Employee deactivated', { requestId: req.id, employeeId });

    res.json({ success: true, data: { employeeId, isActive: false } });
  } catch (err) {
    next(err);
  }
});

module.exports = router;
