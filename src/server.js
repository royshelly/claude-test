'use strict';

// Must be loaded before any other imports to instrument all modules
require('./tracing');

const app = require('./app');
const { connect } = require('./config/database');
const logger = require('./utils/logger');

const PORT = parseInt(process.env.PORT || '3000', 10);

async function start() {
  try {
    await connect();

    const server = app.listen(PORT, () => {
      logger.info('Employee service started', { port: PORT, env: process.env.NODE_ENV });
    });

    // Graceful shutdown
    const shutdown = async (signal) => {
      logger.info(`${signal} received, shutting down gracefully`);
      server.close(async () => {
        const mongoose = require('mongoose');
        await mongoose.connection.close();
        logger.info('Server and MongoDB connection closed');
        process.exit(0);
      });

      // Force exit if graceful shutdown takes too long
      setTimeout(() => {
        logger.error('Forced shutdown after timeout');
        process.exit(1);
      }, 30000);
    };

    process.on('SIGTERM', () => shutdown('SIGTERM'));
    process.on('SIGINT', () => shutdown('SIGINT'));

    process.on('unhandledRejection', (reason, promise) => {
      logger.error('Unhandled rejection', { reason: String(reason), promise });
    });

    process.on('uncaughtException', (err) => {
      logger.error('Uncaught exception', { error: err.message, stack: err.stack });
      process.exit(1);
    });

    return server;
  } catch (err) {
    logger.error('Failed to start server', { error: err.message });
    process.exit(1);
  }
}

start();
