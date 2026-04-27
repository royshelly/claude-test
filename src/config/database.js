'use strict';

const mongoose = require('mongoose');
const logger = require('../utils/logger');

const MONGO_URI = process.env.MONGO_URI || 'mongodb://localhost:27017/employeedb';

const options = {
  maxPoolSize: parseInt(process.env.MONGO_POOL_SIZE || '10', 10),
  serverSelectionTimeoutMS: 5000,
  socketTimeoutMS: 45000,
  family: 4,
};

let isConnected = false;

async function connect() {
  if (isConnected) return;

  try {
    await mongoose.connect(MONGO_URI, options);
    isConnected = true;
    logger.info('MongoDB connected', { uri: MONGO_URI.replace(/\/\/.*@/, '//<redacted>@') });
  } catch (err) {
    logger.error('MongoDB connection failed', { error: err.message });
    throw err;
  }
}

mongoose.connection.on('disconnected', () => {
  isConnected = false;
  logger.warn('MongoDB disconnected');
});

mongoose.connection.on('reconnected', () => {
  isConnected = true;
  logger.info('MongoDB reconnected');
});

mongoose.connection.on('error', (err) => {
  logger.error('MongoDB error', { error: err.message });
});

function isHealthy() {
  return mongoose.connection.readyState === 1;
}

module.exports = { connect, isHealthy };
