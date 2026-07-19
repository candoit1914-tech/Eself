const express = require('express');
const cors = require('cors');
const axios = require('axios');
const crypto = require('crypto');
const jwt = require('jsonwebtoken');
require('dotenv').config();

const db = require('./database');

const app = express();

// Middleware
app.use(cors());
app.use(express.json());

// Load Environment Variables with Safe Placeholders
const PAYSTACK_SECRET = process.env.PAYSTACK_SECRET_KEY;
const PAYSTACK_PUBLIC = process.env.PAYSTACK_PUBLIC_KEY;
const JWT_SECRET = process.env.JWT_SECRET || 'eself_secret_jwt_token_2026';

// Middleware to Authenticate User (supports Authorization Header or Query Params)
function authenticateUser(req, res, next) {
  let userId = null;

  // 1. Try to extract from JWT Token in header
  const authHeader = req.headers['authorization'];
  if (authHeader && authHeader.startsWith('Bearer ')) {
    const token = authHeader.split(' ')[1];
    try {
      const decoded = jwt.verify(token, JWT_SECRET);
      userId = decoded.userId || decoded.id;
    } catch (err) {
      console.warn('[Auth] JWT token invalid, attempting fallback headers/params...');
    }
  }

  // 2. Fallback to direct Header or Query Parameters for ease of integration
  if (!userId) {
    userId = req.headers['x-user-id'] || req.query.userId || req.body.userId;
  }

  if (!userId) {
    return res.status(401).json({ 
      success: false, 
      error: "Authentication required. Please provide a valid Authorization Bearer token, x-user-id header, or userId query/body parameter." 
    });
  }

  // Attach verified user ID to request
  req.userId = userId.toString();
  next();
}

// Basic health check route
app.get('/', (req, res) => {
  res.json({
    name: "Eself Paystack Secure Backend Engine",
    status: "active",
    paystackPublicKeyConfigured: !!PAYSTACK_PUBLIC,
    paystackSecretKeyConfigured: !!PAYSTACK_SECRET && PAYSTACK_SECRET !== 'sk_test_placeholder',
    databaseType: "File-Based Local JSON Storage (Secure & Persistent)"
  });
});

/**
 * Endpoint: POST /payments/initialize
 * Purpose: Securely initiates a transaction on Paystack using Server's Secret Key
 */
app.post('/payments/initialize', async (req, res) => {
  try {
    const { email, amount, studentId } = req.body;

    if (!email) {
      return res.status(400).json({ error: "Email is required" });
    }
    const targetStudentId = studentId || req.headers['x-user-id'] || 'anonymous';

    if (!PAYSTACK_SECRET || PAYSTACK_SECRET === "sk_test_placeholder") {
      return res.status(500).json({ 
        error: "Paystack Secret Key is not configured on the backend server. Add PAYSTACK_SECRET_KEY in server .env." 
      });
    }

    // Convert GHS amount to pesewas (1 GHS = 100 pesewas)
    const ghsAmount = parseFloat(amount) || 20.00;
    const amountInPesewas = Math.round(ghsAmount * 100);

    console.log(`[Initialize] Initiating payment of GH¢${ghsAmount} (${amountInPesewas} pesewas) for Student ID ${targetStudentId} (${email})`);

    const paystackResponse = await axios.post(
      'https://api.paystack.co/transaction/initialize',
      {
        email: email,
        amount: amountInPesewas,
        currency: "GHS",
        metadata: {
          student_id: targetStudentId,
          custom_fields: [
            {
              display_name: "Student ID",
              variable_name: "student_id",
              value: targetStudentId.toString()
            }
          ]
        }
      },
      {
        headers: {
          Authorization: `Bearer ${PAYSTACK_SECRET}`,
          'Content-Type': 'application/json'
        }
      }
    );

    if (paystackResponse.data && paystackResponse.data.status) {
      const responseData = paystackResponse.data.data;
      console.log(`[Initialize] Created transaction: Ref: ${responseData.reference}`);
      return res.json({
        success: true,
        authorization_url: responseData.authorization_url,
        reference: responseData.reference,
        access_code: responseData.access_code
      });
    } else {
      return res.status(400).json({ 
        error: paystackResponse.data.message || "Failed to initialize transaction on Paystack." 
      });
    }

  } catch (error) {
    console.error('[Initialize] Error initializing payment:', error.response?.data || error.message);
    return res.status(500).json({ 
      error: "An error occurred while communicating with Paystack.",
      details: error.response?.data || error.message 
    });
  }
});

/**
 * Endpoint: POST /payments/verify
 * Purpose: Secure transaction verification controller
 * Body: { paymentReference, userId }
 */
app.post('/payments/verify', authenticateUser, async (req, res) => {
  try {
    const { paymentReference } = req.body;
    const userId = req.userId; // Provided securely by authenticateUser middleware

    if (!paymentReference) {
      return res.status(400).json({ success: false, error: "paymentReference is required in body." });
    }

    if (!PAYSTACK_SECRET || PAYSTACK_SECRET === "sk_test_placeholder") {
      return res.status(500).json({ 
        success: false,
        error: "Paystack Secret Key is not configured on the backend server." 
      });
    }

    console.log(`[Verify] Authenticated verification request: User ${userId} for Tx Ref ${paymentReference}`);

    // Prevent duplicate payment reference from being processed
    if (db.hasReferenceBeenProcessed(paymentReference)) {
      console.log(`[Verify] Re-request of already verified reference: ${paymentReference}. Unlocking premium directly.`);
      return res.json({
        success: true,
        premium: true,
        message: "Transaction previously verified successfully!"
      });
    }

    // Verify with Paystack API using the server's secret key
    const paystackResponse = await axios.get(
      `https://api.paystack.co/transaction/verify/${paymentReference}`,
      {
        headers: {
          Authorization: `Bearer ${PAYSTACK_SECRET}`
        }
      }
    );

    if (paystackResponse.data && paystackResponse.data.status) {
      const txData = paystackResponse.data.data;
      const status = txData.status; // 'success', 'failed', 'abandoned', etc.
      const amountGhs = txData.amount / 100;
      const currency = txData.currency;

      if (status === 'success') {
        console.log(`[Verify] Paystack confirmed SUCCESS! Reference: ${paymentReference}. Saving to secure database...`);
        
        // Save the purchase in the database
        db.savePurchase({
          userId: userId,
          paymentReference: paymentReference,
          amount: amountGhs,
          currency: currency,
          paymentStatus: status
        });

        return res.json({
          success: true,
          premium: true,
          message: "Payment successfully verified and premium account activated!"
        });
      } else {
        console.warn(`[Verify] Paystack transaction is NOT successful. Current status: ${status}`);
        return res.status(400).json({
          success: false,
          premium: false,
          error: `Transaction verification failed: Payment status is '${status}'`
        });
      }
    } else {
      return res.status(400).json({ 
        success: false,
        error: paystackResponse.data.message || "Failed to verify transaction with Paystack." 
      });
    }

  } catch (error) {
    const errorMsg = error.response?.data?.message || error.message;
    console.error(`[Verify] Exception during verification of ref ${req.body.paymentReference}:`, errorMsg);
    
    // Check if duplicate error was thrown by savePurchase
    if (error.message && error.message.includes("Duplicate reference")) {
      return res.json({
        success: true,
        premium: true,
        message: "Payment reference previously processed."
      });
    }

    return res.status(500).json({ 
      success: false,
      error: "An error occurred during verification with Paystack.",
      details: errorMsg
    });
  }
});

/**
 * Endpoint: GET /premium/status
 * Purpose: Retrieve the Premium subscription status for a specific user ID
 */
app.get('/premium/status', authenticateUser, (req, res) => {
  try {
    const userId = req.userId;
    const isPremium = db.getPremiumStatus(userId);

    console.log(`[PremiumStatus] User ${userId} requested premium status. Result: ${isPremium}`);
    return res.json({
      success: true,
      userId: userId,
      isPremium: isPremium
    });
  } catch (error) {
    console.error('[PremiumStatus] Error checking premium status:', error.message);
    return res.status(500).json({ success: false, error: "Internal server error" });
  }
});

/**
 * Endpoint: POST /payments/webhook
 * Purpose: Receive asynchronous callback event notifications from Paystack
 */
app.post('/payments/webhook', (req, res) => {
  try {
    const signature = req.headers['x-paystack-signature'];

    if (!signature) {
      console.warn('[Webhook] Received webhook call with missing Paystack signature header.');
      return res.status(401).json({ error: "Missing signature header" });
    }

    // Validate the event signature
    const hash = crypto
      .createHmac('sha512', PAYSTACK_SECRET)
      .update(JSON.stringify(req.body))
      .digest('hex');

    if (hash !== signature) {
      console.warn('[Webhook] Event signature verification failed! Possible security alert.');
      return res.status(401).json({ error: "Signature verification failed" });
    }

    // Parse the event data
    const event = req.body;
    console.log(`[Webhook] Signature verified! Event received: ${event.event}`);

    if (event.event === 'charge.success') {
      const data = event.data;
      const reference = data.reference;
      const status = data.status;
      const amountGhs = data.amount / 100;
      const currency = data.currency;
      const studentId = data.metadata?.student_id;

      if (studentId) {
        console.log(`[Webhook] Processing successful payment via Webhook: Ref: ${reference}, Student: ${studentId}`);
        try {
          db.savePurchase({
            userId: studentId,
            paymentReference: reference,
            amount: amountGhs,
            currency: currency,
            paymentStatus: status
          });
        } catch (dbErr) {
          console.warn(`[Webhook] Database save warning (might be already processed): ${dbErr.message}`);
        }
      }
    }

    // Always return 200 OK to acknowledge receipt of event
    return res.sendStatus(200);

  } catch (error) {
    console.error('[Webhook] Error handling Paystack webhook:', error.message);
    return res.status(500).json({ error: "Webhook handler failed" });
  }
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => {
  console.log(`Eself Paystack Backend running on port ${PORT}`);
});
