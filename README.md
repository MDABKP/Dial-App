# Dialer

Android ডায়ালার অ্যাপ (Kotlin + Jetpack Compose, minSdk 29)।

## মোবাইল থেকে রিলিজ বের করা
1. Repo-তে `.github/workflows/release.yml` ফাইল থাকতে হবে (Add file > Create new file)।
2. Settings > Secrets and variables > Actions-এ চারটি secret থাকতে হবে।
3. `project.zip` repo-র মূল ফোল্ডারে আপলোড করুন, বাকিটা Actions নিজে করবে।
4. কয়েক মিনিট পর **Releases** পেজে `Dialer-<version>.apk` পাবেন।

কোড বদলালে নতুন `project.zip` আপলোড করুন (পুরনো `app` ফোল্ডার মুছে নতুনটা বসবে)।
