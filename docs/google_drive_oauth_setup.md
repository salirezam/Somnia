# Google Cloud & Drive Backup Setup Guide (For Developers / Self-Hosters)

> **Note for end users:** If you install an official signed APK from [GitHub Releases](https://github.com/salirezam/Somnia/releases), you do **not** need to follow this guide — simply tap the **Account** icon inside Somnia and sign in with Google.
>
> Follow this guide only if you are **building Somnia from source with your own signing keystore** (or creating your own Google Cloud project).

---

## Step 1 — Create a Free Google Cloud Project
1. Go to [Google Cloud Console](https://console.cloud.google.com/).
2. Click the project dropdown in the top bar → **New Project**.
3. Name it `Somnia` (no billing account is required) and click **Create**.
4. Make sure the new `Somnia` project is selected in the top bar.

---

## Step 2 — Enable Google Drive API
1. Open **APIs & Services → Library** (or visit https://console.cloud.google.com/apis/library/drive.googleapis.com).
2. Search for **Google Drive API**.
3. Click **Enable** (if it already says **Manage**, it is enabled).

---

## Step 3 — Configure Google Auth Platform (Branding & OAuth Consent)
1. In the left menu, open **Google Auth Platform** (or **APIs & Services → OAuth consent screen**).
2. Click **Get Started** (if not yet configured):
   - **App name:** `Somnia`
   - **User support email:** Select your Gmail address from the dropdown.
   - **Audience:** Select **External**.
   - **Contact Information:** Enter your Gmail address.
   - Accept the Google API Services User Data Policy and click **Create**.
3. Open **Branding** and fill in the required links (Google requires these before enabling **Publish app**; leave **App logo** empty so it doesn't trigger extra logo review):
   - **Application home page:** `https://github.com/<your-username>/Somnia`
   - **Application privacy policy link:** `https://github.com/<your-username>/Somnia/blob/main/docs/privacy_policy.md`
   - **Application Terms of Service link:** `https://github.com/<your-username>/Somnia/blob/main/LICENSE`
   - **Authorised domains:** Add `github.com`
   - Click **Save**.

---

## Step 4 — Add Required Drive Scopes (Data Access)
1. Under **Google Auth Platform**, open **Data Access** (or **Scopes**).
2. Click **Add or remove scopes**.
3. Add these two **non-sensitive** scopes:
   - `https://www.googleapis.com/auth/drive.appdata` *(hidden private app folder for incremental story/voice backups — Somnia cannot see any of the user's other Drive files)*
   - `https://www.googleapis.com/auth/drive.file` *(optional one-tap Google Drive share links for `.somniastory` / `.somniavoice` bundles)*
4. Click **Update**, then **Save**.

---

## Step 5 — Add Test Users (or Publish to Production)
1. Under **Google Auth Platform**, open **Audience**.
2. Choose one of the two modes:
   - **Testing mode (fastest, zero review):** Under **Test users**, click **+ Add users** and add up to **100 Gmail addresses** (e.g. your own Gmail and family members' Gmail addresses), then click **Save**.
   - **Production mode (public app):** Click **Publish App** so anyone with a Gmail account can sign in without being listed as a test user. Because `drive.appdata` and `drive.file` are non-sensitive scopes, no paid security audit is required.

---

## Step 6 — Create Android OAuth 2.0 Client IDs
Google verifies Android sign-in requests by matching your app's **package name** (`com.salirezam.somnia`) and **signing certificate SHA-1**.

### Get Your SHA-1 Fingerprint(s)
- **Debug keystore (local USB builds):**
  ```powershell
  keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android | Select-String "SHA1:"
  ```
- **Release keystore (signed release APKs):**
  ```powershell
  keytool -list -v -keystore path\to\somnia-release.jks -alias somnia | Select-String "SHA1:"
  ```

### Register the Android Clients in Google Cloud Console
1. Under **Google Auth Platform**, open **Clients** (or **APIs & Services → Credentials → + Create Credentials → OAuth client ID**).
2. Click **+ Create client** (create one for your Release keystore, and optionally a second one for your local Debug keystore):
   - **Application type:** `Android`
   - **Name:** `Somnia Android Release` *(or `Somnia Android Debug`)*
   - **Package name:** `com.salirezam.somnia`
   - **SHA-1 certificate fingerprint:** Paste your SHA-1 from above.
3. Click **Create**.

No client ID needs to be hardcoded in Somnia — Google Play Services automatically matches your signed APK against the registered package name + SHA-1 in your project!

---

## Troubleshooting
- **Error code `10` (`DEVELOPER_ERROR`):** The APK installed on the phone was signed with a keystore whose SHA-1 is not registered under **Clients** for `com.salirezam.somnia`, or Google Drive API is not enabled yet. Wait 1–2 minutes after creating the OAuth client and retry.
- **Error `Access blocked: Somnia has not completed the Google verification process` (`403 access_denied`):** Your app is still in **Testing** mode and the Gmail account trying to sign in isn't listed under **Audience → Test users**. Either add the email to **Test users**, or fill out **Branding** (Step 3) and click **Publish app** under **Audience** (Step 5) to move to **In production**.
- **Error `12501`:** The user closed or cancelled the Google Sign-In dialog.
