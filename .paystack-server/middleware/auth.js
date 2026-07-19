const jwt = require('jsonwebtoken');

const JWT_SECRET = process.env.JWT_SECRET || 'eself_secret_jwt_token_2026';

function authenticate(req, res, next) {
  let userId = null;

  const authHeader = req.headers['authorization'];
  if (authHeader && authHeader.startsWith('Bearer ')) {
    const token = authHeader.split(' ')[1];
    try {
      const decoded = jwt.verify(token, JWT_SECRET);
      userId = decoded.userId || decoded.id;
    } catch (err) {
      console.warn('[Auth] JWT invalid, falling back to headers');
    }
  }

  if (!userId) {
    userId = req.headers['x-user-id'] || req.query.userId || req.body.userId;
  }

  if (!userId) {
    return res.status(401).json({
      success: false,
      error: 'Authentication required. Provide Bearer token, x-user-id header, or userId parameter.'
    });
  }

  req.userId = userId.toString();
  next();
}

module.exports = { authenticate };
