'use strict';

const express = require('express');
const { isHealthy } = require('../config/database');

const router = express.Router();
const startTime = Date.now();

router.get('/live', (req, res) => {
  res.json({ status: 'ok', uptime: Math.floor((Date.now() - startTime) / 1000) });
});

router.get('/ready', (req, res) => {
  if (!isHealthy()) {
    return res.status(503).json({ status: 'not_ready', checks: { mongodb: 'unhealthy' } });
  }
  res.json({ status: 'ready', checks: { mongodb: 'healthy' } });
});

router.get('/startup', (req, res) => {
  const ready = isHealthy();
  if (!ready) {
    return res.status(503).json({ status: 'starting', checks: { mongodb: 'connecting' } });
  }
  res.json({ status: 'started', checks: { mongodb: 'healthy' } });
});

module.exports = router;
