import express from 'express';
import fs from 'fs';
import path from 'path';
import sharp from 'sharp';
import { fileURLToPath } from 'url';
import { db } from '../../database/db.js';
import { sendPushNotification } from '../../utils/firebasePush.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const PUBLIC_DIR = path.join(__dirname, '../../../public');

const router = express.Router();

/**
 * RFC 2426 line folding (max 74 chars per line with leading space on continuations)
 * Required by iOS Contacts.app to reliably parse embedded base64 PHOTO fields
 */
export function foldVCardLine(line) {
  if (!line || line.length <= 74) return line;
  const chunks = [];
  for (let i = 0; i < line.length; i += 74) {
    chunks.push(i === 0 ? line.slice(i, i + 74) : ' ' + line.slice(i, i + 74));
  }
  return chunks.join('\r\n');
}

/**
 * Builds an iOS & Android compatible RFC 2426 vCard 3.0 with mandatory N:, FN:, and folded JPEG PHOTO
 */
export async function buildLeaderVCard(leader, chapter, customEventTag = '') {
  const fullName = (leader.name || 'JCI Leader').trim();
  const parts = fullName.split(/\s+/).filter(Boolean);
  const lastName = parts.length > 1 ? parts[parts.length - 1] : '';
  const firstName = parts.length > 1 ? parts.slice(0, -1).join(' ') : fullName;

  let photoVcardLine = '';
  const photoPathRel = resolveLeaderPhoto(leader, chapter);
  if (photoPathRel) {
    try {
      const cleanPath = photoPathRel.startsWith('/') ? photoPathRel.substring(1) : photoPathRel;
      const fullDiskPath = path.join(PUBLIC_DIR, cleanPath);
      if (fs.existsSync(fullDiskPath)) {
        const fileBuf = fs.readFileSync(fullDiskPath);
        const resizedBuf = await sharp(fileBuf)
          .rotate()
          .resize(400, 400, { fit: 'cover', position: 'center' })
          .jpeg({ quality: 85 })
          .toBuffer();
        photoVcardLine = foldVCardLine(`PHOTO;ENCODING=b;TYPE=JPEG:${resizedBuf.toString('base64')}`);
      } else {
        console.warn('[vCard] Photo file not found on disk:', fullDiskPath);
      }
    } catch (e) {
      console.error('[vCard] Error encoding photo into vCard:', e.message);
    }
  }

  const orgName = leader.chapterName || chapter?.name || 'JCI Tirupati';
  const noteText = customEventTag
    ? `Met at ${customEventTag} • Verified JCI 2027 Leader via JCI LEAD360`
    : 'Verified JCI 2027 Leader via JCI LEAD360';

  return [
    'BEGIN:VCARD',
    'VERSION:3.0',
    `N:${lastName};${firstName};;;`,
    `FN:${fullName}`,
    `ORG:Junior Chamber International (JCI);${orgName}`,
    `TITLE:${leader.role || 'President'}`,
    leader.phone ? `TEL;TYPE=CELL,VOICE:${leader.phone}` : '',
    leader.email ? `EMAIL;TYPE=PREF,INTERNET:${leader.email}` : '',
    photoVcardLine,
    'URL:https://lead.jcitirupatiinnovations.com',
    `NOTE:${noteText}`,
    'END:VCARD'
  ].filter(Boolean).join('\r\n');
}

/**
 * Helper to resolve a leader's personal portrait photo (never accidentally falling back to chapter logo)
 */
function resolveLeaderPhoto(user, chapter) {
  const candidates = [user.photoUrl, user.profilePhotoUrl].filter(Boolean);
  const chapterLogo = chapter?.logoUrl || '';
  for (const url of candidates) {
    if (url && url !== chapterLogo && !url.toLowerCase().includes('chapter_logo')) {
      return url;
    }
  }
  return candidates[0] || '';
}

/**
 * GET /api/card/profile/:userId
 * Returns public digital card profile for web view & QR scanner
 * Separates personal leader photoUrl from chapterLogoUrl
 */
router.get('/profile/:userId', (req, res) => {
  try {
    const { userId } = req.params;
    const users = db.getUsers();
    const user = (userId && db.findUserById(userId)) || users.find(u => u.role === 'PRESIDENT') || users[0];

    if (!user) {
      return res.status(404).json({
        success: false,
        message: 'Leader profile not found in database'
      });
    }

    const chapterName = user.chapterName || 'JCI Tirupati';
    const chapters = db.getChapters() || [];
    const chapter = chapters.find(c => (c.name || '').toLowerCase() === chapterName.toLowerCase()) || chapters[0] || null;
    const leaderPhoto = resolveLeaderPhoto(user, chapter);
    const zone = user.zone || chapter?.zone || 'Zone XXVI';

    res.json({
      success: true,
      leader: {
        id: user.id,
        name: user.name,
        role: user.role || 'PRESIDENT',
        chapter: chapterName,
        zone: zone,
        phone: user.phone || '',
        email: user.email || '',
        website: 'https://lead.jcitirupatiinnovations.com',
        photoUrl: leaderPhoto,
        chapterLogoUrl: chapter?.logoUrl || ''
      }
    });
  } catch (error) {
    console.error('Error fetching card leader profile:', error);
    res.status(500).json({ success: false, message: 'Server error' });
  }
});

/**
 * POST /api/card/exchange
 * Receives visitor contact details submitted from reciprocal QR exchange portal,
 * saves directly to the Leader's Rolodex directory (including custom Event Tag & visitor photo),
 * and returns the Leader's vCard download.
 */
router.post('/exchange', async (req, res) => {
  try {
    const {
      leaderId,
      name,
      phone,
      email,
      company,
      designation,
      city,
      notes,
      photoUrl,
      photoBase64,
      eventTag,
      event
    } = req.body;

    if (!name && !phone && !email) {
      return res.status(400).json({ success: false, message: 'Please provide at least your Name and Phone or Email' });
    }

    const users = db.getUsers();
    const recipientUser = (leaderId && db.findUserById(leaderId)) || users.find(u => u.role === 'PRESIDENT') || users[0];
    const actualLeaderId = recipientUser?.id || leaderId || 'usr_pres_01';

    // Support direct photoUrl OR fallback base64 upload saved cleanly to public/uploads
    let savedVisitorPhotoUrl = (photoUrl || '').trim();
    if (!savedVisitorPhotoUrl && photoBase64 && typeof photoBase64 === 'string') {
      try {
        const match = photoBase64.match(/^data:image\/(\w+);base64,(.+)$/);
        const rawBase64 = match ? match[2] : photoBase64;
        const imgBuf = Buffer.from(rawBase64, 'base64');
        const uploadDir = path.join(process.cwd(), 'public', 'uploads');
        if (!fs.existsSync(uploadDir)) fs.mkdirSync(uploadDir, { recursive: true });
        const filename = `visitor_${Date.now()}_${Math.floor(Math.random() * 10000)}.jpg`;
        const outPath = path.join(uploadDir, filename);
        await sharp(imgBuf)
          .rotate()
          .resize(800, 800, { fit: 'inside', withoutEnlargement: true })
          .jpeg({ quality: 85 })
          .toFile(outPath);
        savedVisitorPhotoUrl = `/uploads/${filename}`;
      } catch (b64Err) {
        console.warn('[Exchange] Failed decoding fallback photoBase64:', b64Err.message);
      }
    }

    const resolvedEventTag = (eventTag || event || '').trim() || 'QR Reciprocal Exchange';
    const isCustomEvent = Boolean((eventTag || event || '').trim());

    const newContact = {
      id: `c_recip_${Date.now()}`,
      userId: actualLeaderId,
      name: (name || 'Visitor').trim(),
      company: (company || '').trim(),
      designation: (designation || '').trim(),
      phone: (phone || '').trim(),
      email: (email || '').trim(),
      website: '',
      photoUrl: savedVisitorPhotoUrl,
      address: city ? `${city.trim()}` : '',
      eventTag: resolvedEventTag,
      locationName: isCustomEvent ? resolvedEventTag : 'Digital Contact Exchange',
      city: (city || '').trim(),
      notes: notes
        ? `Exchange note: ${notes.trim()}`
        : isCustomEvent
          ? `Exchanged via Custom Event QR at ${resolvedEventTag}`
          : 'Connected via JCI LEAD360 QR Contact Exchange',
      followUpDate: '',
      capturedAt: new Date().toISOString()
    };

    db.saveContact(newContact);

    // Create in-app and push notification with event attribution
    try {
      const eventSuffix = isCustomEvent ? ` at ${resolvedEventTag}` : '';
      const notifItem = {
        id: `notif_exchange_${Date.now()}`,
        title: `📇 New Contact Exchanged: ${newContact.name}`,
        message: `${newContact.name} (${newContact.designation || 'Visitor'} at ${newContact.company || newContact.city || resolvedEventTag}) scanned your QR${eventSuffix} and exchanged contacts.`,
        type: 'contact_exchange',
        targetUserId: actualLeaderId,
        targetRole: recipientUser?.role || 'PRESIDENT',
        contactId: newContact.id,
        data: { contactId: newContact.id, eventTag: resolvedEventTag }
      };
      db.saveNotification(notifItem);

      sendPushNotification({
        token: recipientUser?.fcmToken || undefined,
        topic: 'presidents',
        title: isCustomEvent ? `📇 New Contact at ${resolvedEventTag}!` : `📇 New Contact Exchanged!`,
        body: `${newContact.name} scanned your QR code${eventSuffix} and exchanged contacts.`,
        data: {
          contactId: newContact.id,
          eventTag: resolvedEventTag,
          openScreen: 'scan_card'
        }
      });
    } catch (notifErr) {
      console.warn('[Exchange] Failed to create notification for leader:', notifErr.message);
    }

    const leader = recipientUser || {
      name: 'Leader',
      role: 'PRESIDENT',
      chapterName: 'JCI Chapter',
      phone: '',
      email: ''
    };
    const chapters = db.getChapters() || [];
    const chapter = chapters.find(c => (c.name || '').toLowerCase() === (leader.chapterName || '').toLowerCase()) || chapters[0] || null;

    // Build iOS & Android compatible RFC 2426 vCard 3.0 (with N:, FN:, and folded 400x400 JPEG PHOTO)
    const vCardData = await buildLeaderVCard(leader, chapter, isCustomEvent ? resolvedEventTag : '');

    res.json({
      success: true,
      message: 'Your details have been exchanged! You can now save the Leader to your contacts.',
      vcard: vCardData,
      contact: newContact,
      leader: {
        name: leader.name,
        role: leader.role,
        chapter: leader.chapterName || 'JCI Tirupati',
        phone: leader.phone || '+91 98765 43210',
        email: leader.email || 'president@jcitirupati.com'
      }
    });
  } catch (error) {
    console.error('Error exchanging contact:', error);
    res.status(500).json({ success: false, message: 'Failed to complete contact exchange' });
  }
});

export default router;
