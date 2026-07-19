const express = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { readDb, writeDb } = require('../models/database');

const router = express.Router();
const JWT_SECRET = process.env.JWT_SECRET || 'eself_secret_jwt_token_2026';
const JWT_EXPIRES_IN = process.env.JWT_EXPIRES_IN || '30d';

// POST /auth/register
router.post('/register', async (req, res) => {
  try {
    const { name, email, password, phone, school, jhsLevel } = req.body;

    if (!email || !password) {
      return res.status(400).json({ success: false, error: 'Email and password are required' });
    }

    const db = readDb();
    const existing = db.users.find(u => u.email === email);
    if (existing) {
      return res.status(409).json({ success: false, error: 'Email already registered' });
    }

    const hashedPassword = await bcrypt.hash(password, 12);
    const user = {
      id: Date.now().toString(),
      name: name || 'Student',
      email,
      password: hashedPassword,
      phone: phone || '',
      school: school || '',
      jhsLevel: jhsLevel || 3,
      isPremium: false,
      premiumExpiryTimestamp: 0,
      allowedExamsCount: 0,
      createdAt: new Date().toISOString()
    };

    db.users.push(user);
    writeDb(db);

    const token = jwt.sign({ userId: user.id, email: user.email }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

    const { password: _, ...safeUser } = user;
    return res.json({ success: true, token, user: safeUser });
  } catch (error) {
    console.error('[Auth] Register error:', error.message);
    return res.status(500).json({ success: false, error: 'Registration failed' });
  }
});

// POST /auth/login
router.post('/login', async (req, res) => {
  try {
    const { email, password } = req.body;

    if (!email || !password) {
      return res.status(400).json({ success: false, error: 'Email and password are required' });
    }

    const db = readDb();
    const user = db.users.find(u => u.email === email);
    if (!user) {
      return res.status(401).json({ success: false, error: 'Invalid email or password' });
    }

    const validPassword = await bcrypt.compare(password, user.password);
    if (!validPassword) {
      return res.status(401).json({ success: false, error: 'Invalid email or password' });
    }

    const token = jwt.sign({ userId: user.id, email: user.email }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

    const { password: _, ...safeUser } = user;
    return res.json({ success: true, token, user: safeUser });
  } catch (error) {
    console.error('[Auth] Login error:', error.message);
    return res.status(500).json({ success: false, error: 'Login failed' });
  }
});

// GET /auth/me
router.get('/me', require('../middleware/auth').authenticate, (req, res) => {
  try {
    const db = readDb();
    const user = db.users.find(u => u.id === req.userId);
    if (!user) {
      return res.status(404).json({ success: false, error: 'User not found' });
    }
    const { password: _, ...safeUser } = user;
    return res.json({ success: true, user: safeUser });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to fetch user' });
  }
});

module.exports = router;
