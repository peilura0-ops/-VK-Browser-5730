import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.media.*;
import javax.microedition.media.control.*;
import javax.microedition.io.*;
import javax.microedition.io.file.*;
import java.io.*;
import java.util.Enumeration;
import java.util.Vector;

/** Nokia HD Player - cover-style home screen and URL playback for S60. */
public final class NokiaHDPlayer extends MIDlet implements CommandListener {
    private final Display display = Display.getDisplay(this);
    private HomeScreen home;
    private String status = "Ready";
    private final Command open = new Command("Browse files", Command.SCREEN, 1);
    private final Command openUrl = new Command("Open URL", Command.SCREEN, 2);
    private final Command findStream = new Command("Find stream from page", Command.SCREEN, 3);
    private final Command exit = new Command("Exit", Command.EXIT, 4);
    private Player player;

    public NokiaHDPlayer() { home = new HomeScreen(); }

    protected void startApp() { display.setCurrent(home); }
    protected void pauseApp() { }
    protected void destroyApp(boolean unconditional) { closePlayer(); }

    public void commandAction(Command c, Displayable d) {
        if (c == open) showRoots();
        else if (c == openUrl) showUrlInput();
        else if (c == findStream) showPageInput();
        else if (c == exit) { closePlayer(); notifyDestroyed(); }
    }

    /** Main screen doubles as the app's illustrated cover. */
    private final class HomeScreen extends Canvas {
        HomeScreen() {
            addCommand(open);
            addCommand(openUrl);
            addCommand(findStream);
            addCommand(exit);
            setCommandListener(NokiaHDPlayer.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(9, 15, 25); g.fillRect(0, 0, w, h);
            g.setColor(17, 29, 44); g.fillRect(0, 0, w, 46);
            g.setColor(48, 198, 226); g.fillRect(0, 44, w, 2);

            g.setColor(245, 249, 252);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString("NOKIA HD PLAYER", 10, 8, Graphics.TOP | Graphics.LEFT);
            g.setColor(145, 169, 188);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("MOVIE PLAYER  /  S60 EDITION", 10, 27, Graphics.TOP | Graphics.LEFT);

            // Illustrated cover artwork, drawn with MIDP primitives (no external image required).
            int cx = w / 2;
            g.setColor(19, 42, 61); g.fillRoundRect(14, 58, w - 28, 112, 12, 12);
            g.setColor(26, 73, 94); g.fillRoundRect(23, 67, w - 46, 94, 10, 10);
            g.setColor(39, 139, 166); g.fillArc(cx - 36, 72, 72, 72, 0, 360);
            g.setColor(48, 198, 226); g.fillArc(cx - 29, 79, 58, 58, 0, 360);
            g.setColor(255, 255, 255);
            int[] tx = {cx - 7, cx - 7, cx + 15};
            int[] ty = {91, 126, 108};
            g.fillTriangle(tx[0], ty[0], tx[1], ty[1], tx[2], ty[2]);
            g.setColor(223, 244, 250);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("YOUR VIDEO LIBRARY", cx, 143, Graphics.HCENTER | Graphics.TOP);

            g.setColor(24, 39, 55); g.fillRoundRect(10, 181, w - 20, 42, 8, 8);
            g.setColor(48, 198, 226); g.fillRect(10, 181, 3, 42);
            g.setColor(143, 166, 185);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("PLAYER STATUS", 20, 186, Graphics.TOP | Graphics.LEFT);
            g.setColor(240, 247, 251);
            g.drawString(status, 20, 202, Graphics.TOP | Graphics.LEFT);

            g.setColor(137, 159, 177);
            g.drawString("MP4  /  3GP  /  M4V", cx, 239, Graphics.HCENTER | Graphics.TOP);
            g.drawString("Files on C: and E:  •  Internet URLs", cx, 256, Graphics.HCENTER | Graphics.TOP);
            g.setColor(48, 198, 226); g.fillRect(0, h - 4, w, 4);
        }
    }

    private void showUrlInput() {
        final TextBox box = new TextBox("Open video URL", "https://", 512, TextField.URL);
        final Command play = new Command("Play", Command.OK, 1);
        final Command back = new Command("Back", Command.BACK, 2);
        box.addCommand(play);
        box.addCommand(back);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == back) { display.setCurrent(home); return; }
                if (c == play) {
                    String address = trim(box.getString());
                    if (!(address.startsWith("http://") || address.startsWith("https://"))) {
                        showError("Enter a full HTTP or HTTPS video address.");
                        return;
                    }
                    play(address);
                }
            }
        });
        display.setCurrent(box);
    }

    /** Ask for a public page URL and look only for standard, openly declared media links. */
    private void showPageInput() {
        final TextBox box = new TextBox("Find video on page", "https://", 512, TextField.URL);
        final Command find = new Command("Find", Command.OK, 1);
        final Command back = new Command("Back", Command.BACK, 2);
        box.addCommand(find);
        box.addCommand(back);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == back) { display.setCurrent(home); return; }
                if (c == find) {
                    String page = trim(box.getString());
                    if (!(page.startsWith("http://") || page.startsWith("https://"))) {
                        showError("Enter a full HTTP or HTTPS page address.");
                        return;
                    }
                    findPublicMedia(page);
                }
            }
        });
        display.setCurrent(box);
    }

    /** Fetch a small public HTML page and inspect standard video tags and Open Graph metadata.
     * This does not execute JavaScript or bypass logins, DRM, paywalls, or access controls. */
    private void findPublicMedia(String page) {
        HttpConnection connection = null;
        InputStream input = null;
        try {
            connection = (HttpConnection)Connector.open(page, Connector.READ, true);
            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty("Accept", "text/html,*/*");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            String type = connection.getHeaderField("Content-Type");
            if (type != null && type.toLowerCase().indexOf("text/html") < 0)
                throw new IOException("The address is not an HTML page.");
            input = connection.openInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int total = 0, count;
            while ((count = input.read(buffer)) != -1 && total < 262144) {
                int allowed = count;
                if (total + allowed > 262144) allowed = 262144 - total;
                bytes.write(buffer, 0, allowed);
                total += allowed;
            }
            String html = new String(bytes.toByteArray(), "UTF-8");
            String media = findDeclaredMedia(html, page);
            if (media == null)
                throw new IOException("No direct public MP4/3GP/M4V link was found in standard HTML video tags or Open Graph metadata.");
            play(media);
        } catch (Exception ex) {
            showError("Could not find a directly declared compatible video. This finder supports public HTML video/source tags and og:video metadata only; it cannot process JavaScript players or protected streams.\n\n" + ex.toString());
        } finally {
            if (input != null) try { input.close(); } catch (IOException ignored) { }
            if (connection != null) try { connection.close(); } catch (IOException ignored) { }
        }
    }

    private String findDeclaredMedia(String html, String page) {
        String lower = html.toLowerCase();
        String[] keys = {"og:video:url", "og:video", "content=\""};
        for (int i = 0; i < 2; i++) {
            int p = lower.indexOf(keys[i]);
            if (p >= 0) {
                int tagStart = lower.lastIndexOf("<meta", p);
                int tagEnd = lower.indexOf(">", p);
                if (tagStart >= 0 && tagEnd > p) {
                    String tag = html.substring(tagStart, tagEnd + 1);
                    String candidate = attribute(tag, "content");
                    if (isDirectMedia(candidate)) return resolveUrl(page, cleanUrl(candidate));
                }
            }
        }
        int p = 0;
        while (p < lower.length()) {
            int video = lower.indexOf("<video", p);
            int source = lower.indexOf("<source", p);
            int next = video < 0 ? source : (source < 0 ? video : Math.min(video, source));
            if (next < 0) break;
            int end = lower.indexOf(">", next);
            if (end < 0) break;
            String tag = html.substring(next, end + 1);
            String candidate = attribute(tag, "src");
            if (isDirectMedia(candidate)) return resolveUrl(page, cleanUrl(candidate));
            p = end + 1;
        }
        p = 0;
        while (p < lower.length()) {
            int a = lower.indexOf("href", p);
            if (a < 0) break;
            int end = lower.indexOf(">", a);
            if (end < 0) break;
            String tag = html.substring(Math.max(0, lower.lastIndexOf("<", a)), end + 1);
            String candidate = attribute(tag, "href");
            if (isDirectMedia(candidate)) return resolveUrl(page, cleanUrl(candidate));
            p = end + 1;
        }
        return null;
    }

    private String attribute(String tag, String name) {
        String lower = tag.toLowerCase();
        int p = lower.indexOf(name.toLowerCase());
        while (p >= 0) {
            int before = p - 1;
            if (before >= 0 && (lower.charAt(before) == ' ' || lower.charAt(before) == '<')) {
                int eq = lower.indexOf("=", p + name.length());
                if (eq > 0) {
                    int q = eq + 1;
                    while (q < tag.length() && tag.charAt(q) <= ' ') q++;
                    if (q < tag.length() && (tag.charAt(q) == '"' || tag.charAt(q) == '\'')) {
                        char quote = tag.charAt(q++);
                        int finish = tag.indexOf(quote, q);
                        if (finish > q) return tag.substring(q, finish);
                    }
                }
            }
            p = lower.indexOf(name.toLowerCase(), p + name.length());
        }
        return null;
    }

    private boolean isDirectMedia(String value) {
        if (value == null) return false;
        String v = value.toLowerCase();
        int q = v.indexOf('?'); if (q >= 0) v = v.substring(0, q);
        int hash = v.indexOf('#'); if (hash >= 0) v = v.substring(0, hash);
        return v.endsWith(".mp4") || v.endsWith(".3gp") || v.endsWith(".m4v");
    }

    private String cleanUrl(String value) {
        String v = value;
        int amp = v.indexOf("&amp;"); if (amp >= 0) v = v.substring(0, amp) + "&" + v.substring(amp + 5);
        return v;
    }

    private String resolveUrl(String page, String media) {
        if (media.startsWith("http://") || media.startsWith("https://")) return media;
        int scheme = page.indexOf("://");
        int hostEnd = page.indexOf("/", scheme + 3);
        String origin = hostEnd < 0 ? page : page.substring(0, hostEnd);
        if (media.startsWith("/")) return origin + media;
        int slash = page.lastIndexOf("/");
        return page.substring(0, slash + 1) + media;
    }

    private String trim(String s) {
        int a = 0, b = s.length();
        while (a < b && s.charAt(a) <= ' ') a++;
        while (b > a && s.charAt(b - 1) <= ' ') b--;
        return s.substring(a, b);
    }

    private void showRoots() {
        final List roots = new List("Choose storage", List.IMPLICIT);
        roots.append("Phone memory (C:)", null);
        roots.append("Memory card (E:)", null);
        roots.addCommand(new Command("Back", Command.BACK, 1));
        roots.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { display.setCurrent(home); return; }
                browse("file:///" + (roots.getSelectedIndex() == 0 ? "C:/" : "E:/"));
            }
        });
        display.setCurrent(roots);
    }

    private void browse(final String path) {
        final List list = new List(path, List.IMPLICIT);
        final Vector targets = new Vector();
        list.append("[ parent folder ]", null); targets.addElement("..");
        FileConnection dir = null;
        try {
            dir = (FileConnection)Connector.open(path, Connector.READ);
            Enumeration e = dir.list();
            while (e.hasMoreElements()) {
                String name = (String)e.nextElement();
                if (name.endsWith("/") || isVideo(name)) {
                    list.append(name, null); targets.addElement(path + name);
                }
            }
        } catch (Exception ex) {
            showError("Cannot browse this location. JSR-75 may be unavailable.\n" + ex.toString());
            return;
        } finally { if (dir != null) try { dir.close(); } catch (IOException ignored) { } }

        list.addCommand(new Command("Back", Command.BACK, 1));
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { showRoots(); return; }
                int i = list.getSelectedIndex();
                if (i < 0 || i >= targets.size()) return;
                String target = (String)targets.elementAt(i);
                if ("..".equals(target)) {
                    String p = parent(path);
                    if (p == null) showRoots(); else browse(p);
                } else if (target.endsWith("/")) browse(target);
                else play(target);
            }
        });
        display.setCurrent(list);
    }

    private String parent(String path) {
        if (path == null || path.length() < 12) return null;
        int slash = path.lastIndexOf('/', path.length() - 2);
        if (slash < 9) return null;
        return path.substring(0, slash + 1);
    }

    private boolean isVideo(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".mp4") || n.endsWith(".3gp") || n.endsWith(".m4v");
    }

    /** Follow ordinary HTTP redirects before handing the media URL to JSR-135. */
    private String followRedirects(String address) throws IOException {
        String current = address;
        for (int i = 0; i < 5; i++) {
            HttpConnection connection = null;
            try {
                connection = (HttpConnection)Connector.open(current, Connector.READ, true);
                connection.setRequestMethod(HttpConnection.GET);
                int code = connection.getResponseCode();
                if (code == HttpConnection.HTTP_MOVED_PERM ||
                    code == HttpConnection.HTTP_MOVED_TEMP ||
                    code == HttpConnection.HTTP_SEE_OTHER ||
                    code == 307 || code == 308) {
                    String next = connection.getHeaderField("Location");
                    if (next == null || next.length() == 0) return current;
                    if (next.startsWith("/")) {
                        String base = current;
                        int scheme = base.indexOf("://");
                        int slash = base.indexOf('/', scheme + 3);
                        base = slash < 0 ? base : base.substring(0, slash);
                        current = base + next;
                    } else {
                        current = next;
                    }
                } else {
                    return current;
                }
            } finally {
                if (connection != null) try { connection.close(); } catch (IOException ignored) { }
            }
        }
        return current;
    }

    private boolean isYouTubeOrVkPage(String address) {
        String a = address.toLowerCase();
        return a.indexOf("youtube.com/") >= 0 || a.indexOf("youtu.be/") >= 0 ||
               a.indexOf("vk.com/video") >= 0 || a.indexOf("vkvideo.ru/") >= 0;
    }

    private String linkHint(String address) {
        String a = address.toLowerCase();
        if (isYouTubeOrVkPage(address))
            return "This is a YouTube/VK webpage link. Java ME cannot extract its protected video stream by itself; a compatible resolver service is still required.";
        if (a.indexOf(".m3u8") >= 0)
            return "This is an HLS/M3U8 stream. The phone's JSR-135 player may not support HLS playlists or their codecs.";
        return "Try a direct MP4/3GP media URL. Redirects are followed automatically, but the phone still needs a compatible codec.";
    }

    /** Accepts local files and HTTP(S) links, including ordinary redirect URLs. */
    private void play(String locator) {
        closePlayer();
        status = "Opening video...";
        home.repaint();
        try {
            String playableLocator = locator;
            if (locator.startsWith("http://") || locator.startsWith("https://"))
                playableLocator = followRedirects(locator);
            player = Manager.createPlayer(playableLocator);
            player.realize();
            VideoControl vc = (VideoControl)player.getControl("VideoControl");
            if (vc == null) throw new MediaException("VideoControl is unavailable");
            Item video = (Item)vc.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, null);
            if (video == null) throw new MediaException("Video display is unavailable");

            Form screen = new Form("Now playing");
            screen.append(video);
            screen.addCommand(new Command("Stop", Command.STOP, 1));
            screen.addCommand(new Command("Home", Command.BACK, 2));
            screen.setCommandListener(new CommandListener() {
                public void commandAction(Command c, Displayable d) {
                    if (c.getCommandType() == Command.STOP || c.getCommandType() == Command.BACK) {
                        closePlayer();
                        status = "Stopped";
                        display.setCurrent(home);
                        home.repaint();
                    }
                }
            });
            // Show the GUI video item before starting playback. On MIDP devices,
            // starting first can leave the video surface black on the initial screen.
            // USE_GUI_PRIMITIVE does not use setDisplayFullScreen(); that method is
            // intended for direct-video display mode.
            display.setCurrent(screen);
            player.prefetch();
            player.start();
            status = "Playing";
            home.repaint();
        } catch (Exception ex) {
            closePlayer();
            status = "Cannot play this source";
            home.repaint();
            showError("The phone could not play this source. " + linkHint(locator) +
                "\n\nDetails: " + ex.toString());
        }
    }

    private void closePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            try { player.close(); } catch (Exception ignored) { }
            player = null;
        }
    }

    private void showError(String message) {
        Alert a = new Alert("Nokia HD Player", message, null, AlertType.ERROR);
        a.setTimeout(Alert.FOREVER);
        a.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) { display.setCurrent(home); }
        });
        display.setCurrent(a);
    }
}