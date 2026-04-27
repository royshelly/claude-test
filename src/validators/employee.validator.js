'use strict';

const Joi = require('joi');

const departments = ['Engineering', 'Product', 'Marketing', 'Sales', 'HR', 'Finance', 'Operations', 'Legal', 'Design', 'Support'];

const createEmployeeSchema = Joi.object({
  employeeId: Joi.string().trim().max(50).required(),
  firstName: Joi.string().trim().min(1).max(100).required(),
  lastName: Joi.string().trim().min(1).max(100).required(),
  email: Joi.string().email().lowercase().required(),
  department: Joi.string().valid(...departments).required(),
  role: Joi.string().trim().max(150).required(),
  salary: Joi.number().min(0).required(),
  startDate: Joi.date().iso().default(Date.now),
  managerId: Joi.string().allow(null, '').default(null),
  location: Joi.object({
    country: Joi.string().trim().max(100),
    city: Joi.string().trim().max(100),
    remote: Joi.boolean().default(false),
  }).default({}),
  metadata: Joi.object().pattern(Joi.string(), Joi.string()).default({}),
});

const updateEmployeeSchema = Joi.object({
  firstName: Joi.string().trim().min(1).max(100),
  lastName: Joi.string().trim().min(1).max(100),
  email: Joi.string().email().lowercase(),
  department: Joi.string().valid(...departments),
  role: Joi.string().trim().max(150),
  salary: Joi.number().min(0),
  isActive: Joi.boolean(),
  managerId: Joi.string().allow(null, ''),
  location: Joi.object({
    country: Joi.string().trim().max(100),
    city: Joi.string().trim().max(100),
    remote: Joi.boolean(),
  }),
  metadata: Joi.object().pattern(Joi.string(), Joi.string()),
}).min(1);

const listEmployeesSchema = Joi.object({
  page: Joi.number().integer().min(1).default(1),
  limit: Joi.number().integer().min(1).max(100).default(20),
  department: Joi.string().valid(...departments),
  isActive: Joi.boolean(),
  search: Joi.string().trim().max(200),
  sortBy: Joi.string().valid('lastName', 'startDate', 'salary', 'createdAt').default('createdAt'),
  sortOrder: Joi.string().valid('asc', 'desc').default('desc'),
});

module.exports = { createEmployeeSchema, updateEmployeeSchema, listEmployeesSchema };
