'use strict';

const { createLogger, format, transports } = require('winston');
const { combine, timestamp, errors, json, colorize, simple } = format;

const isDevelopment = process.env.NODE_ENV === 'development';

const logger = createLogger({
  level: process.env.LOG_LEVEL || 'info',
  defaultMeta: {
    service: process.env.OTEL_SERVICE_NAME || 'employee-service',
    environment: process.env.NODE_ENV || 'production',
  },
  format: combine(
    errors({ stack: true }),
    timestamp({ format: 'ISO' }),
    json()
  ),
  transports: [
    new transports.Console({
      format: isDevelopment ? combine(colorize(), simple()) : combine(timestamp(), json()),
    }),
  ],
  exitOnError: false,
});

module.exports = logger;
