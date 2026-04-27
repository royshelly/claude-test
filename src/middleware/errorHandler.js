'use strict';

const { trace, SpanStatusCode } = require('@opentelemetry/api');
const logger = require('../utils/logger');
const { errorCount } = require('../utils/metrics');

class AppError extends Error {
  constructor(message, statusCode, code) {
    super(message);
    this.statusCode = statusCode;
    this.code = code;
    this.isOperational = true;
  }
}

function notFoundHandler(req, res) {
  res.status(404).json({
    success: false,
    error: { code: 'NOT_FOUND', message: `Route ${req.method} ${req.originalUrl} not found` },
  });
}

// eslint-disable-next-line no-unused-vars
function errorHandler(err, req, res, next) {
  const span = trace.getActiveSpan();
  const requestId = req.id;

  let statusCode = err.statusCode || 500;
  let code = err.code || 'INTERNAL_ERROR';
  let message = err.message || 'An unexpected error occurred';

  // Mongoose validation error
  if (err.name === 'ValidationError') {
    statusCode = 422;
    code = 'VALIDATION_ERROR';
    message = Object.values(err.errors).map((e) => e.message).join(', ');
  }

  // Mongoose duplicate key
  if (err.code === 11000) {
    statusCode = 409;
    code = 'DUPLICATE_KEY';
    const field = Object.keys(err.keyPattern || {})[0] || 'field';
    message = `Duplicate value for ${field}`;
  }

  // Mongoose cast error
  if (err.name === 'CastError') {
    statusCode = 400;
    code = 'INVALID_ID';
    message = `Invalid value for ${err.path}`;
  }

  errorCount.add(1, { status_code: String(statusCode), error_code: code });

  if (span) {
    span.setStatus({ code: SpanStatusCode.ERROR, message });
    span.setAttribute('error.type', code);
    span.setAttribute('http.status_code', statusCode);
  }

  if (statusCode >= 500) {
    logger.error('Unhandled error', { requestId, error: err.message, stack: err.stack, code });
  } else {
    logger.warn('Client error', { requestId, error: message, code, statusCode });
  }

  res.status(statusCode).json({
    success: false,
    requestId,
    error: { code, message },
    ...(process.env.NODE_ENV === 'development' && { stack: err.stack }),
  });
}

module.exports = { AppError, errorHandler, notFoundHandler };
