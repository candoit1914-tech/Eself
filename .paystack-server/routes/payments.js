const express = require('express');
const axios = require('axios');
const crypto = require('crypto');
const { v4: uuidv4 } = require('uuid');
const { readDb, writeDb } = require('../models/database');
const { authenticate } = require('../middleware/auth');

const router = express.Router();
const PAYSTACK_SECRET = process.env.PAYSTACK_SECRET_KEY;

// POST /payments/initialize
router.post('/initialize', authenticate, async (req, res) => {
  try {
    const { email, amount, studentId } = req.body;

    if (!email) {
      return res.status(400).json({ success: false, error: 'Email is required' });
    }

    if (!PAYSTACK_SECRET || PAYSTACK_SECRET === 'sk_test_placeholder') {
      return res.status(500).json({ success: false, error: 'Paystack Secret Key not configured' });
    }

    const ghsAmount = parseFloat(amount) || 20.00;
    const amountInPesewas = Math.round(ghsAmount * 100);
    const targetStudentId = studentId || req.userId;

    console.log(`[Initialize] GH¢${ghsAmount} (${amountInPesewas}pes) for Student ${targetStudentId}`);

    const paystackResponse = await axios.post(
      'https://api.paystack.co/transaction/initialize',
      {
        email,
        amount: amountInPesewas,
        currency: 'GHS',
        metadata: {
          student_id: targetStudentId,
          custom_fields: [
            { display_name: 'Student ID', variable_name: 'student_id', value: targetStudentId.toString() }
          ]
        }
      },
      { headers: { Authorization: `Bearer ${PAYSTACK_SECRET}`, 'Content-Type': 'application/json' } }
    );

    if (paystackResponse.data && paystackResponse.data.status) {
      const d = paystackResponse.data.data;
      console.log(`[Initialize] Ref: ${d.reference}`);

      // Record transaction
      const db = readDb();
      db.transactions.push({
        id: uuidv4(),
        userId: targetStudentId.toString(),
        reference: d.reference,
        amount: ghsAmount,
        currency: 'GHS',
        status: 'pending',
        createdAt: new Date().toISOString()
      });
      writeDb(db);

      return res.json({
        success: true,
        authorization_url: d.authorization_url,
        reference: d.reference,
        access_code: d.access_code
      });
    } else {
      return res.status(400).json({ success: false, error: paystackResponse.data.message || 'Failed to initialize' });
    }
  } catch (error) {
    console.error('[Initialize] Error:', error.response?.data || error.message);
    return res.status(500).json({ success: false, error: 'Payment initialization failed', details: error.response?.data || error.message });
  }
});

// POST /payments/verify
router.post('/verify', authenticate, async (req, res) => {
  try {
    const { paymentReference } = req.body;
    const userId = req.userId;

    if (!paymentReference) {
      return res.status(400).json({ success: false, error: 'paymentReference is required' });
    }

    if (!PAYSTACK_SECRET || PAYSTACK_SECRET === 'sk_test_placeholder') {
      return res.status(500).json({ success: false, error: 'Paystack Secret Key not configured' });
    }

    const db = readDb();
    const alreadyProcessed = db.purchases.some(p => p.paymentReference === paymentReference);
    if (alreadyProcessed) {
      return res.json({ success: true, premium: true, message: 'Transaction previously verified' });
    }

    const paystackResponse = await axios.get(
      `https://api.paystack.co/transaction/verify/${paymentReference}`,
      { headers: { Authorization: `Bearer ${PAYSTACK_SECRET}` } }
    );

    if (paystackResponse.data && paystackResponse.data.status) {
      const txData = paystackResponse.data.data;
      const status = txData.status;
      const amountGhs = txData.amount / 100;
      const currency = txData.currency;

      if (status === 'success') {
        console.log(`[Verify] SUCCESS! Ref: ${paymentReference}`);

        const purchase = {
          id: db.purchases.length + 1,
          userId: userId.toString(),
          paymentReference,
          amount: amountGhs,
          currency,
          paymentStatus: status,
          purchaseDate: new Date().toISOString(),
          receiptId: `ESELF-RCT-${Date.now()}-${Math.random().toString(36).substr(2, 6).toUpperCase()}`
        };
        db.purchases.push(purchase);

        // Update transaction
        const tx = db.transactions.find(t => t.reference === paymentReference);
        if (tx) tx.status = 'success';

        // Determine credits based on amount
        let credits = 0;
        if (amountGhs >= 5.00 && amountGhs < 10.00) credits = 1;
        else if (amountGhs >= 10.00 && amountGhs < 20.00) credits = 3;
        else if (amountGhs >= 20.00) credits = 6;

        const user = db.users.find(u => u.id === userId.toString());
        if (user) {
          user.allowedExamsCount = (user.allowedExamsCount || 0) + credits;
          db.premiumUsers[userId.toString()] = { isPremium: true, unlockedAt: new Date().toISOString() };
        }

        writeDb(db);

        return res.json({
          success: true,
          premium: true,
          credits,
          receiptId: purchase.receiptId,
          message: `Payment verified! ${credits} exam credits activated.`
        });
      } else {
        return res.status(400).json({ success: false, premium: false, error: `Payment status: ${status}` });
      }
    } else {
      return res.status(400).json({ success: false, error: paystackResponse.data.message || 'Verification failed' });
    }
  } catch (error) {
    console.error('[Verify] Error:', error.response?.data?.message || error.message);
    return res.status(500).json({ success: false, error: 'Verification failed', details: error.response?.data?.message || error.message });
  }
});

// GET /payments/history
router.get('/history', authenticate, (req, res) => {
  try {
    const db = readDb();
    const userPurchases = db.purchases.filter(p => p.userId === req.userId.toString());
    return res.json({ success: true, transactions: userPurchases });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to fetch transaction history' });
  }
});

// GET /payments/receipt/:reference
router.get('/receipt/:reference', authenticate, (req, res) => {
  try {
    const db = readDb();
    const purchase = db.purchases.find(p => p.paymentReference === req.params.reference && p.userId === req.userId.toString());
    if (!purchase) {
      return res.status(404).json({ success: false, error: 'Receipt not found' });
    }
    return res.json({ success: true, receipt: purchase });
  } catch (error) {
    return res.status(500).json({ success: false, error: 'Failed to fetch receipt' });
  }
});

// POST /payments/webhook (Paystack callback - no auth needed)
router.post('/webhook', (req, res) => {
  try {
    const signature = req.headers['x-paystack-signature'];
    const webhookSecret = process.env.PAYSTACK_WEBHOOK_SECRET;

    if (webhookSecret && signature) {
      const hash = crypto.createHmac('sha512', webhookSecret).update(JSON.stringify(req.body)).digest('hex');
      if (hash !== signature) {
        console.warn('[Webhook] Signature verification failed!');
        return res.status(401).json({ error: 'Invalid signature' });
      }
    }

    const event = req.body;
    console.log(`[Webhook] Event: ${event.event}`);

    if (event.event === 'charge.success') {
      const data = event.data;
      const reference = data.reference;
      const studentId = data.metadata?.student_id;
      const amountGhs = data.amount / 100;

      if (studentId) {
        const db = readDb();
        const exists = db.purchases.some(p => p.paymentReference === reference);
        if (!exists) {
          db.purchases.push({
            id: db.purchases.length + 1,
            userId: studentId.toString(),
            paymentReference: reference,
            amount: amountGhs,
            currency: data.currency,
            paymentStatus: 'success',
            purchaseDate: new Date().toISOString(),
            receiptId: `ESELF-RCT-${Date.now()}-${Math.random().toString(36).substr(2, 6).toUpperCase()}`
          });
          writeDb(db);
        }
      }
    }

    return res.sendStatus(200);
  } catch (error) {
    console.error('[Webhook] Error:', error.message);
    return res.status(500).json({ error: 'Webhook handler failed' });
  }
});

module.exports = router;
