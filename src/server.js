import express from 'express';
import cors from 'cors';
import dotenv from 'dotenv';
import path from 'path';
import fs from 'fs';
import { fileURLToPath } from 'url';

import authRoutes from './modules/auth/authRoutes.js';
import userRoutes from './modules/users/userRoutes.js';
import templateRoutes from './modules/templates/templateRoutes.js';
import uploadRoutes from './modules/upload/uploadRoutes.js';
import contactRoutes from './modules/contacts/contactRoutes.js';
import exchangeRoutes, { buildLeaderVCard } from './modules/contacts/exchangeRoutes.js';
import vendorRoutes from './modules/vendor/vendorRoutes.js';
import memberRoutes from './modules/members/memberRoutes.js';
import sharp from 'sharp';
import { db } from './database/db.js';
import { seedInitialData } from './database/seed.js';

dotenv.config();

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
const PORT = process.env.PORT || 5087;

// Security & Parsing
app.use(cors());
app.use(express.json({ limit: '50mb' }));
app.use(express.urlencoded({ extended: true, limit: '50mb' }));

// Static frontend serving & Upload storage
app.use(express.static(path.join(__dirname, '../public')));
app.use('/assets', express.static(path.join(__dirname, '../public/assets')));
app.use('/uploads', express.static(path.join(__dirname, '../public/uploads')));

// API Routes
app.use('/api/auth', authRoutes);
app.use('/api/users', userRoutes);
app.use('/api/templates', templateRoutes);
app.use('/api/upload', uploadRoutes);
app.use('/api/contacts', contactRoutes);
app.use('/api/card', exchangeRoutes);
app.use('/api/vendor', vendorRoutes);
app.use('/api/members', memberRoutes);

// Public member signup landing page: /join/:chapterId
app.get('/join/:chapterId?', (req, res) => {
  res.sendFile(path.join(__dirname, '../public/join.html'));
});

// Direct download vCard endpoint (100% dynamic from store.json with embedded photo)
app.get('/card/:userId/vcf', async (req, res) => {
  const { userId } = req.params;
  const users = db.getUsers();
  const user = (userId && db.findUserById(userId)) || users.find(u => u.role === 'PRESIDENT') || users[0];

  if (!user) {
    return res.status(404).send('Leader not found');
  }

  const chapters = db.getChapters() || [];
  const chapter = chapters.find(c => (c.name || '').toLowerCase() === (user.chapterName || '').toLowerCase()) || chapters[0] || null;
  const vCardData = await buildLeaderVCard(user, chapter, String(req.query.event || '').trim());

  res.setHeader('Content-Type', 'text/vcard; charset=utf-8');
  res.setHeader('Content-Disposition', `attachment; filename="${(user.name || 'JCI_Leader').replace(/\s+/g, '_')}_JCI.vcf"`);
  res.send(vCardData);
});

// Public reciprocal contact card landing page: /card/:userId
app.get('/card/:userId?', (req, res) => {
  res.sendFile(path.join(__dirname, '../public/card.html'));
});

// Health check endpoint
app.get('/api/health', (req, res) => {
  res.json({
    status: 'online',
    app: 'JCI LEAD360',
    port: PORT,
    timestamp: new Date().toISOString()
  });
});

// Global error handling middleware
app.use((err, req, res, next) => {
  console.error('[Unhandled Server Error]:', err);
  res.status(err.status || 500).json({
    success: false,
    message: err.message || 'Internal Server Error'
  });
});

// Initialize database seed & start listening
seedInitialData();

app.listen(PORT, '0.0.0.0', () => {
  console.log(`===============================================`);
  console.log(`🚀 JCI LEAD360 Server running on port ${PORT}`);
  console.log(`📡 Health Check: http://localhost:${PORT}/api/health`);
  console.log(`🌐 Environment: ${process.env.NODE_ENV || 'development'}`);
  console.log(`===============================================`);
});

export default app;
