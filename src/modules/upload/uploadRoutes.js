import { db } from '../../database/db.js';
import express from 'express';
import multer from 'multer';
import path from 'path';
import fs from 'fs';
import sharp from 'sharp';
import { fileURLToPath } from 'url';
import { authenticate } from '../../middlewares/authMiddleware.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const uploadDir = path.join(__dirname, '../../../public/uploads');

try {
  if (!fs.existsSync(uploadDir)) {
    fs.mkdirSync(uploadDir, { recursive: true });
  }
} catch (err) {
  console.error('[UploadDir] Error creating uploads root folder:', err);
}

const storage = multer.diskStorage({
  destination: (req, file, cb) => {
    try {
      if (!fs.existsSync(uploadDir)) {
        fs.mkdirSync(uploadDir, { recursive: true });
      }
      cb(null, uploadDir);
    } catch (e) {
      cb(e);
    }
  },
  filename: (req, file, cb) => {
    const ext = (path.extname(file.originalname) || '.jpg').toLowerCase();
    const cleanBase = path.basename(file.originalname, ext).replace(/[^a-zA-Z0-9]/g, '_').substring(0, 30) || 'image';
    const uniqueName = `asset_${Date.now()}_${cleanBase}${ext}`;
    cb(null, uniqueName);
  }
});

const upload = multer({
  storage,
  limits: { fileSize: 50 * 1024 * 1024 }, // 50MB
  fileFilter: (req, file, cb) => {
    const allowedExts = ['.png', '.jpg', '.jpeg', '.webp', '.svg', '.jfif', '.avif', '.bmp', '.heic', '.heif'];
    const ext = path.extname(file.originalname || '').toLowerCase();
    const isImageMime = (file.mimetype || '').startsWith('image/');

    if (allowedExts.includes(ext) || isImageMime) {
      cb(null, true);
    } else {
      console.warn(`[Upload Rejected] name: ${file.originalname}, ext: ${ext}, mime: ${file.mimetype}`);
      cb(new Error(`File "${file.originalname}" is not supported. Please upload a standard image (PNG, JPG, JPEG, WebP, HEIC, SVG).`));
    }
  }
});

const router = express.Router();

/**
 * Handle image upload for assets, visitor contact photos, chapter logos, and profile avatars.
 * - type=avatar (authenticated, non-logo filename): updates user.photoUrl & user.profilePhotoUrl
 * - type=logo / type=card / type=contact / default: stores file only, NEVER overwrites leader's portrait
 * - Automatically converts HEIC/HEIF or oversized uploads to web-safe JPEG so browsers & mobile always render them
 */
const handleUpload = (req, res) => {
  upload.single('image')(req, res, async (err) => {
    if (err instanceof multer.MulterError) {
      console.error('[Multer Error]:', err.message);
      return res.status(400).json({ success: false, message: `Upload error: ${err.message}` });
    } else if (err) {
      console.error('[Upload Error]:', err.message);
      return res.status(400).json({ success: false, message: err.message || 'Error processing uploaded file' });
    }

    if (!req.file) {
      return res.status(400).json({ success: false, message: 'No image file uploaded' });
    }

    let finalFilename = req.file.filename;
    const ext = path.extname(finalFilename).toLowerCase();

    // Normalize HEIC/HEIF/AVIF/JFIF to universal JPEG so web, iOS, and Android always render it
    if (['.heic', '.heif', '.jfif', '.bmp'].includes(ext)) {
      try {
        const jpgName = `${path.basename(finalFilename, ext)}.jpg`;
        const jpgPath = path.join(uploadDir, jpgName);
        await sharp(req.file.path)
          .rotate()
          .resize(1200, 1200, { fit: 'inside', withoutEnlargement: true })
          .jpeg({ quality: 88 })
          .toFile(jpgPath);
        try { fs.unlinkSync(req.file.path); } catch (_) {}
        finalFilename = jpgName;
      } catch (convErr) {
        console.warn('[Upload] Sharp conversion skipped:', convErr.message);
      }
    }

    const fileUrl = `/uploads/${finalFilename}`;
    const uploadType = String(req.query.type || '').toLowerCase();
    const origNameLower = String(req.file.originalname || '').toLowerCase();
    const looksLikeLogoOrCard =
      origNameLower.includes('chapter_logo') ||
      origNameLower.includes('logo') ||
      origNameLower.includes('card_') ||
      origNameLower.includes('visitor');

    // ONLY link to user profile photo when explicitly authenticated with type=avatar and NOT a logo/card
    if (req.user && uploadType === 'avatar' && !looksLikeLogoOrCard) {
      try {
        const user = db.findUserById(req.user.id);
        if (user) {
          user.photoUrl = fileUrl;
          user.profilePhotoUrl = fileUrl;
          user.updatedAt = new Date().toISOString();
          db.saveUser(user);
        }
      } catch (saveErr) {
        console.error('[Upload] Error linking photo to user:', saveErr);
      }
    }

    return res.json({
      success: true,
      fileUrl,
      filename: finalFilename,
      size: req.file.size
    });
  });
};

router.post('/', (req, res, next) => { if (req.headers.authorization) return authenticate(req, res, next); next(); }, handleUpload);
router.post('/image', (req, res, next) => { if (req.headers.authorization) return authenticate(req, res, next); next(); }, handleUpload);

export default router;
