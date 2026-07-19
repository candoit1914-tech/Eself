const express = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { readDb } = require('../models/database');

const router = express.Router();
const JWT_SECRET = process.env.JWT_SECRET || 'eself_secret_jwt_token_2026';

// Admin auth middleware
function adminAuth(req, res, next) {
  const authHeader = req.headers['authorization'];
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ success: false, error: 'Admin authentication required' });
  }
  const token = authHeader.split(' ')[1];
  try {
    const decoded = jwt.verify(token, JWT_SECRET);
    if (!decoded.isAdmin) {
      return res.status(403).json({ success: false, error: 'Admin access required' });
    }
    req.adminId = decoded.userId;
    next();
  } catch (err) {
    return res.status(401).json({ success: false, error: 'Invalid admin token' });
  }
}

// POST /admin/login
router.post('/login', async (req, res) => {
  try {
    const { email, password } = req.body;
    const adminEmail = process.env.ADMIN_EMAIL || 'admin@eself.com';
    const adminPassword = process.env.ADMIN_PASSWORD || 'change_this_in_production';

    if (email !== adminEmail || password !== adminPassword) {
      return res.status(401).json({ success: false, error: 'Invalid admin credentials' });
    }

    const token = jwt.sign({ userId: 'admin', email: adminEmail, isAdmin: true }, JWT_SECRET, { expiresIn: '7d' });
    return res.json({ success: true, token });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Admin login failed' });
  }
});

// GET /admin/dashboard
router.get('/dashboard', adminAuth, (req, res) => {
  try {
    const db = readDb();
    const totalUsers = db.users.length;
    const totalPurchases = db.purchases.length;
    const totalRevenue = db.purchases.reduce((sum, p) => sum + (p.amount || 0), 0);
    const premiumUsers = Object.keys(db.premiumUsers).length;
    const recentTransactions = db.transactions.slice(-10).reverse();

    return res.json({
      success: true,
      dashboard: {
        totalUsers,
        totalPurchases,
        totalRevenue: Math.round(totalRevenue * 100) / 100,
        premiumUsers,
        recentTransactions
      }
    });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to load dashboard' });
  }
});

// GET /admin/users
router.get('/users', adminAuth, (req, res) => {
  try {
    const db = readDb();
    const safeUsers = db.users.map(({ password, ...u }) => u);
    return res.json({ success: true, users: safeUsers });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to fetch users' });
  }
});

// GET /admin/transactions
router.get('/transactions', adminAuth, (req, res) => {
  try {
    const db = readDb();
    return res.json({ success: true, transactions: db.transactions.slice(-50).reverse() });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to fetch transactions' });
  }
});

module.exports = router;
