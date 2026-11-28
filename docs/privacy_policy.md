# Somnia Privacy Policy

Last updated: November 28, 2026

Somnia is a free, non-commercial family bedtime-story Android application. Your privacy and your family's voice data are strictly yours.

## 1. Local-First Data Storage
- All stories, recorded voice samples, generated narrations, and illustrations are stored **locally on your Android device**.
- Somnia does **not** operate any central server, analytics, advertising, or tracking.

## 2. Optional Google Account & Google Drive Backup
- Signing in with a Google (Gmail) account is **100% optional**.
- If you sign in and enable **Auto-backup to Google Drive**, Somnia requests only two minimal, non-sensitive Google Drive scopes:
  - `https://www.googleapis.com/auth/drive.appdata`: Used solely to back up and restore your own Somnia stories, voices, audio, and covers inside a private hidden app folder in **your own** Google Drive. Somnia cannot see, read, or modify any of your other Google Drive files.
  - `https://www.googleapis.com/auth/drive.file`: Used only when you explicitly choose *"Share via Google Drive Link"* to upload a `.somniastory` or `.somniavoice` file that you created.
- You can disable Google Drive backup or sign out at any time inside Somnia's **Account & Backup** sheet, and you can revoke Somnia's access anytime at [myaccount.google.com/permissions](https://myaccount.google.com/permissions).

## 3. Third-Party AI Engines
- If you choose to use external TTS or image engines (such as your own Google Colab Raavi server, Cloudflare Workers AI, Google Gemini API, or Hugging Face Spaces), only the text or voice sample needed to synthesize that story/image is sent directly from your device to the service you selected.

## 4. Contact
For any privacy questions, please open an issue at https://github.com/salirezam/Somnia/issues or contact `s.alireza.mohammadi@gmail.com`.
