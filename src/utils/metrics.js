'use strict';

const { metrics } = require('@opentelemetry/api');

const meter = metrics.getMeter('employee-service', '1.0.0');

const httpRequestDuration = meter.createHistogram('http_request_duration_ms', {
  description: 'HTTP request duration in milliseconds',
  unit: 'ms',
});

const httpRequestTotal = meter.createCounter('http_requests_total', {
  description: 'Total number of HTTP requests',
});

const dbOperationDuration = meter.createHistogram('db_operation_duration_ms', {
  description: 'Database operation duration in milliseconds',
  unit: 'ms',
});

const employeeCount = meter.createUpDownCounter('employees_total', {
  description: 'Total number of employees in the system',
});

const errorCount = meter.createCounter('errors_total', {
  description: 'Total number of errors',
});

module.exports = {
  httpRequestDuration,
  httpRequestTotal,
  dbOperationDuration,
  employeeCount,
  errorCount,
};
