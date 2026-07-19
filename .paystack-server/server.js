const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const rateLimit = require('express-rate-limit');
require('dotenv').config();

const authRoutes = require('./routes/auth');
const paymentRoutes = require('./routes/payments');
const premiumRoutes = require('./routes/premium');
const adminRoutes = require('./routes/admin');
const { fraudCheck } = require('./middleware/fraud');

const app = express();

// Security middleware
app.use(helmet());
app.use(cors());
app.use(express.json({ limit: '10mb' }));

// API rate limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  message: { success: false, error: 'Too many requests, please try again later.' }
});
app.use('/api/', limiter);

// Stricter rate limit for payment endpoints
const paymentLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 10,
  message: { success: false, error: 'Too many payment requests. Please slow down.' }
});
app.use('/payments/initialize', paymentLimiter);
app.use('/payments/verify', paymentLimiter);

// Fraud protection on payment routes
app.use('/payments', fraudCheck);

// Routes
app.use('/auth', authRoutes);
app.use('/payments', paymentRoutes);
app.use('/premium', premiumRoutes);
app.use('/admin', adminRoutes);

// Health check
app.get('/', (req, res) => {
  res.json({
    name: 'Eself Paystack Server',
    version: '1.0.0',
    status: 'active',
    paystackConfigured: !!(process.env.PAYSTACK_SECRET_KEY && process.env.PAYSTACK_SECRET_KEY !== 'sk_test_placeholder'),
    features: [
      'JWT Authentication',
      'Paystack Payments',
      'Webhook Processing',
      'Transaction History',
      'Receipt Generation',
      'Admin Dashboard',
      'Fraud Protection',
      'API Rate Limiting',
      'HTTPS/SSL Security (use reverse proxy)'
    ]
  });
});

// 404 handler
app.use((req, res) => {
  res.status(404).json({ success: false, error: 'Endpoint not found' });
});

// Error handler
app.use((err, req, res, next) => {
  console.error('[Server] Unhandled error:', err.message);
  res.status(500).json({ success: false, error: 'Internal server error' });
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => {
  console.log(`Server running on port ${PORT}`);
});
