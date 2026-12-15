# GitHub-ready V2.1 verification

Executed locally: Kotlin standalone parser, 20 synthetic cases + 2 identity checks passed. Node 22.16 SQLite mock D1: 6 test groups passed, including fail-closed missing/equal secrets. XML, workflow YAML syntax and JSON config parsed. ZIP checked for required root and hidden paths.

Not executed: Android Gradle build, GitHub Actions, real Samsung A12, Cloudflare provisioning/deployment. No APK supplied. Cloudflare button requires replacing the repository owner/name; D1 provisioning depends on the Cloudflare setup UI. No dependency lockfile generated (network not used). Generic parser not verified for every provider. Data is notification-derived, not official transaction proof.
