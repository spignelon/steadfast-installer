package app.steadfast.installer;

import java.util.List;

/** Which releases to offer, and what counts as a genuine Steadfast download. Plain Java, so it can be tested. */
final class Releases {
    static final String PACKAGE = "app.steadfast.launcher";
    /** SHA-256 of the certificate every Steadfast release is signed with. Anything else is refused. */
    static final String CERT_SHA256 = "555cc179cf38291681883127fc54a24bf23ff1086a96a4a3c739d66cd16c526f";
    static final String API = "https://api.github.com/repos/spignelon/steadfast-launcher/releases?per_page=30";
    static final String DOWNLOADS = "https://github.com/spignelon/steadfast-launcher/releases/download/";

    static final class Release {
        final String tag, published, apkUrl;
        final boolean prerelease, draft;

        Release(String tag, String published, String apkUrl, boolean prerelease, boolean draft) {
            this.tag = tag; this.published = published; this.apkUrl = apkUrl;
            this.prerelease = prerelease; this.draft = draft;
        }

        String version() { return tag.startsWith("v") ? tag.substring(1) : tag; }

        boolean usable() { return !draft && apkUrl != null && apkUrl.startsWith(DOWNLOADS) && apkUrl.endsWith(".apk"); }
    }

    /** The newest full release, or null. */
    static Release stable(List<Release> all) { return newest(all, false); }

    /** The newest pre-release, only when it was published after the newest full release; otherwise null. */
    static Release nightly(List<Release> all) {
        Release n = newest(all, true), s = stable(all);
        return n != null && (s == null || n.published.compareTo(s.published) > 0) ? n : null;
    }

    private static Release newest(List<Release> all, boolean prerelease) {
        Release best = null;
        for (Release r : all) {
            if (r.prerelease != prerelease || !r.usable()) continue;
            if (best == null || r.published.compareTo(best.published) > 0) best = r; // ISO-8601 sorts as text
        }
        return best;
    }

    static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) out.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        return out.toString();
    }
}
