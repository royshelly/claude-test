'use strict';

const request = require('supertest');
const mongoose = require('mongoose');
const app = require('../src/app');
const Employee = require('../src/models/employee');

// Mock OpenTelemetry to avoid network calls in tests
jest.mock('../src/tracing', () => ({}));
jest.mock('../src/utils/metrics', () => ({
  httpRequestDuration: { record: jest.fn() },
  httpRequestTotal: { add: jest.fn() },
  dbOperationDuration: { record: jest.fn() },
  employeeCount: { add: jest.fn() },
  errorCount: { add: jest.fn() },
}));

const MONGO_TEST_URI = process.env.MONGO_TEST_URI || 'mongodb://localhost:27017/employee_test';

const sampleEmployee = {
  employeeId: 'EMP-001',
  firstName: 'Jane',
  lastName: 'Doe',
  email: 'jane.doe@example.com',
  department: 'Engineering',
  role: 'Senior Software Engineer',
  salary: 120000,
  startDate: '2023-01-15',
};

beforeAll(async () => {
  await mongoose.connect(MONGO_TEST_URI);
});

afterAll(async () => {
  await mongoose.connection.dropDatabase();
  await mongoose.connection.close();
});

beforeEach(async () => {
  await Employee.deleteMany({});
});

describe('POST /api/v1/employees', () => {
  it('creates a new employee', async () => {
    const res = await request(app).post('/api/v1/employees').send(sampleEmployee);
    expect(res.status).toBe(201);
    expect(res.body.success).toBe(true);
    expect(res.body.data.employeeId).toBe('EMP-001');
    expect(res.body.data.fullName).toBe('Jane Doe');
  });

  it('returns 400 for missing required fields', async () => {
    const res = await request(app).post('/api/v1/employees').send({ firstName: 'Only' });
    expect(res.status).toBe(400);
    expect(res.body.success).toBe(false);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('returns 409 for duplicate employeeId', async () => {
    await Employee.create(sampleEmployee);
    const res = await request(app).post('/api/v1/employees').send(sampleEmployee);
    expect(res.status).toBe(409);
    expect(res.body.error.code).toBe('DUPLICATE_KEY');
  });
});

describe('GET /api/v1/employees', () => {
  beforeEach(async () => {
    await Employee.create([
      sampleEmployee,
      { ...sampleEmployee, employeeId: 'EMP-002', email: 'john.smith@example.com', firstName: 'John', lastName: 'Smith', department: 'Product' },
    ]);
  });

  it('returns paginated list of employees', async () => {
    const res = await request(app).get('/api/v1/employees');
    expect(res.status).toBe(200);
    expect(res.body.success).toBe(true);
    expect(res.body.data).toHaveLength(2);
    expect(res.body.pagination.total).toBe(2);
  });

  it('filters by department', async () => {
    const res = await request(app).get('/api/v1/employees?department=Engineering');
    expect(res.status).toBe(200);
    expect(res.body.data).toHaveLength(1);
    expect(res.body.data[0].department).toBe('Engineering');
  });

  it('supports search', async () => {
    const res = await request(app).get('/api/v1/employees?search=Jane');
    expect(res.status).toBe(200);
    expect(res.body.data).toHaveLength(1);
    expect(res.body.data[0].firstName).toBe('Jane');
  });
});

describe('GET /api/v1/employees/:employeeId', () => {
  it('returns employee by ID', async () => {
    await Employee.create(sampleEmployee);
    const res = await request(app).get('/api/v1/employees/EMP-001');
    expect(res.status).toBe(200);
    expect(res.body.data.employeeId).toBe('EMP-001');
  });

  it('returns 404 for unknown employee', async () => {
    const res = await request(app).get('/api/v1/employees/UNKNOWN');
    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe('EMPLOYEE_NOT_FOUND');
  });
});

describe('PATCH /api/v1/employees/:employeeId', () => {
  it('updates employee fields', async () => {
    await Employee.create(sampleEmployee);
    const res = await request(app).patch('/api/v1/employees/EMP-001').send({ salary: 130000, role: 'Staff Engineer' });
    expect(res.status).toBe(200);
    expect(res.body.data.salary).toBe(130000);
    expect(res.body.data.role).toBe('Staff Engineer');
  });

  it('returns 400 for empty update body', async () => {
    await Employee.create(sampleEmployee);
    const res = await request(app).patch('/api/v1/employees/EMP-001').send({});
    expect(res.status).toBe(400);
  });
});

describe('DELETE /api/v1/employees/:employeeId', () => {
  it('soft-deletes an employee', async () => {
    await Employee.create(sampleEmployee);
    const res = await request(app).delete('/api/v1/employees/EMP-001');
    expect(res.status).toBe(200);
    expect(res.body.data.isActive).toBe(false);

    const doc = await Employee.findOne({ employeeId: 'EMP-001' });
    expect(doc.isActive).toBe(false);
  });
});

describe('Health endpoints', () => {
  it('GET /health/live returns ok', async () => {
    const res = await request(app).get('/health/live');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
  });
});
