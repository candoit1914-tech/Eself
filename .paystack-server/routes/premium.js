const express = require('express');
const { readDb } = require('../models/database');
const { authenticate } = require('../middleware/auth');

const router = express.Router();

// GET /premium/status
router.get('/status', authenticate, (req, res) => {
  try {
    const db = readDb();
    const userId = req.userId;
    const user = db.users.find(u => u.id === userId.toString());
    const isPremium = !!db.premiumUsers[userId.toString()]?.isPremium;

    return res.json({
      success: true,
      userId,
      isPremium,
      allowedExamsCount: user?.allowedExamsCount || 0,
      premiumExpiryTimestamp: user?.premiumExpiryTimestamp || 0
    });
  } catch (error) {
    console.error('[PremiumStatus] Error:', error.message);
    return res.status(500).json({ success: false, error: 'Internal server error' });
  }
});

// POST /premium/activate (admin or code-based)
router.post('/activate', authenticate, (req, res) => {
  try {
    const { studentId, credits } = req.body;
    const db = readDb();
    const targetId = studentId || req.userId.toString();

    const user = db.users.find(u => u.id === targetId);
    if (!user) {
      return res.status(404).json({ success: false, error: 'User not found' });
    }

    user.allowedExamsCount = (user.allowedExamsCount || 0) + (credits || 6);
    writeDb(db);

    return res.json({ success: true, message: `${credits || 6} credits activated for user ${targetId}` });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Activation failed' });
  }
});

module.exports = router;
