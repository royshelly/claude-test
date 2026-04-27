'use strict';

const { v4: uuidv4 } = require('uuid');
const { trace } = require('@opentelemetry/api');
const logger = require('../utils/logger');
const { httpRequestDuration, httpRequestTotal } = require('../utils/metrics');

function requestLogger(req, res, next) {
  req.id = req.headers['x-request-id'] || uuidv4();
  req.startTime = Date.now();

  res.setHeader('X-Request-Id', req.id);

  const span = trace.getActiveSpan();
  if (span) {
    span.setAttribute('http.request_id', req.id);
    span.setAttribute('http.route', req.path);
  }

  res.on('finish', () => {
    const duration = Date.now() - req.startTime;
    const labels = {
      method: req.method,
      route: req.route?.path || req.path,
      status_code: String(res.statusCode),
    };

    httpRequestDuration.record(duration, labels);
    httpRequestTotal.add(1, labels);

    logger.info('HTTP request', {
      requestId: req.id,
      method: req.method,
      url: req.originalUrl,
      statusCode: res.statusCode,
      durationMs: duration,
      userAgent: req.headers['user-agent'],
      ip: req.ip,
    });
  });

  next();
}

module.exports = requestLogger;
