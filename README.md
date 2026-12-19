# Dialer

Android ডায়ালার অ্যাপ (Kotlin + Jetpack Compose, minSdk 29)।

## মোবাইল থেকে রিলিজ বের করা
1. Repo-তে `.github/workflows/release.yml` ফাইল থাকতে হবে (Add file > Create new file)।
2. Settings > Secrets and variables > Actions-এ চারটি secret থাকতে হবে।
3. `project.zip` repo-র মূল ফোল্ডারে আপলোড করুন, বাকিটা Actions নিজে করবে।
4. কয়েক মিনিট পর **Releases** পেজে `Dialer-<version>.apk` পাবেন।

কোড বদলালে নতুন `project.zip` আপলোড করুন (পুরনো `app` ফোল্ডার মুছে নতুনটা বসবে)।

## Dial pad & settings

- The dial pad is always open on the Calls tab. Drag its handle down (or press the keypad button) to hide it; a green button brings it back.
- Typing keys searches contacts by letters (T9): 6-2-7 finds "Masum". Numbers match too.
- Long-press: `0` = `+`, `1` = voicemail, `2`–`9` = speed dial (set in Settings → Speed dial).
- Settings (three-dot menu): T9 on/off and match mode, vibration, key tones, speed dial, SIM choice,
  confirm before calling, group repeated calls, SIM badge, contact sort, theme, default phone app.
