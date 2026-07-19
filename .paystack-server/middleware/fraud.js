const { readDb } = require('../models/database');

// Fraud protection: detect suspicious patterns
function fraudCheck(req, res, next) {
  try {
    const db = readDb();
    const userId = req.userId || req.body.userId || req.headers['x-user-id'];

    if (!userId) return next();

    // Check rapid-fire payment attempts (more than 5 in 10 minutes)
    const recentAttempts = db.transactions.filter(t => {
      const txTime = new Date(t.createdAt).getTime();
      const tenMinutesAgo = Date.now() - 10 * 60 * 1000;
      return t.userId === userId.toString() && txTime > tenMinutesAgo;
    });

    if (recentAttempts.length >= 5) {
      console.warn(`[Fraud] Rapid payment attempts detected for user ${userId}`);
      return res.status(429).json({
        success: false,
        error: 'Too many payment attempts. Please wait before trying again.'
      });
    }

    // Check for duplicate reference replay
    const { paymentReference } = req.body;
    if (paymentReference) {
      const duplicateCount = db.purchases.filter(p => p.paymentReference === paymentReference).length;
      if (duplicateCount > 1) {
        console.warn(`[Fraud] Duplicate reference replay detected: ${paymentReference}`);
        return res.status(409).json({
          success: false,
          error: 'This payment has already been processed.'
        });
      }
    }

    next();
  } catch (error) {
    next();
  }
}

module.exports = { fraudCheck };
