import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.media.*;
import javax.microedition.media.control.*;
import javax.microedition.io.*;
import javax.microedition.io.file.*;
import javax.microedition.rms.*;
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
    private final Command library = new Command("Library", Command.SCREEN, 4);
    private final Command exit = new Command("Exit", Command.EXIT, 5);
    private final Vector history = new Vector();
    private final Vector bookmarks = new Vector();
    private final Vector playlist = new Vector();
    private int playlistIndex = -1;
    private String savedLocator;
    private long savedPosition;
    private Player player;
    private String currentLocator;
    private VideoControl videoControl;
    private boolean paused;
    private boolean directMode;
    private VolumeControl volumeControl;
    private int volumeLevel = 80;
    private HttpConnection streamConnection;
    private InputStream streamInput;
    private String activeMimeType;

    public NokiaHDPlayer() { loadLibrary(); home = new HomeScreen(); }

    protected void startApp() { display.setCurrent(home); }
    protected void pauseApp() { }
    protected void destroyApp(boolean unconditional) { closePlayer(); }

    public void commandAction(Command c, Displayable d) {
        if (c == open) showRoots();
        else if (c == openUrl) showUrlInput();
        else if (c == findStream) showPageInput();
        else if (c == library) showLibrary();
        else if (c == exit) { closePlayer(); notifyDestroyed(); }
    }

    /** Main screen doubles as the app's illustrated cover. */
    private final class HomeScreen extends Canvas {
        HomeScreen() {
            addCommand(open);
            addCommand(openUrl);
            addCommand(findStream);
            addCommand(library);
            addCommand(exit);
            setCommandListener(NokiaHDPlayer.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            // Deep navy background with subtle geometric accents.
            g.setColor(7, 13, 24); g.fillRect(0, 0, w, h);
            g.setColor(11, 25, 42); g.fillRect(0, 0, w, 82);
            g.setColor(16, 43, 62); g.fillArc(w - 92, -42, 130, 130, 0, 360);
            g.setColor(20, 57, 75); g.fillArc(w - 70, -20, 86, 86, 0, 360);
            g.setColor(47, 198, 225); g.fillRect(0, 79, w, 2);

            g.setColor(242, 249, 253);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString("NOKIA", 13, 10, Graphics.TOP | Graphics.LEFT);
            g.setColor(61, 211, 231);
            g.drawString("HD PLAYER", 13, 29, Graphics.TOP | Graphics.LEFT);
            g.setColor(151, 177, 195);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("YOUR PERSONAL MOVIE CENTER", 13, 53, Graphics.TOP | Graphics.LEFT);

            // Large illustrated movie tile.
            int cardX = 10, cardY = 91, cardW = w - 20;
            g.setColor(17, 36, 54); g.fillRoundRect(cardX, cardY, cardW, 105, 12, 12);
            g.setColor(25, 66, 88); g.fillRoundRect(cardX + 5, cardY + 5, cardW - 10, 95, 10, 10);
            g.setColor(38, 121, 145); g.fillArc(w / 2 - 31, cardY + 10, 62, 62, 0, 360);
            g.setColor(54, 203, 226); g.fillArc(w / 2 - 25, cardY + 16, 50, 50, 0, 360);
            g.setColor(255, 255, 255);
            g.fillTriangle(w / 2 - 5, cardY + 26, w / 2 - 5, cardY + 56, w / 2 + 15, cardY + 41);
            g.setColor(237, 248, 252);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("READY TO PLAY", w / 2, cardY + 77, Graphics.HCENTER | Graphics.TOP);

            // Status panel.
            int sy = 205;
            g.setColor(17, 31, 47); g.fillRoundRect(10, sy, w - 20, 39, 8, 8);
            g.setColor(55, 207, 224); g.fillRoundRect(10, sy, 4, 39, 3, 3);
            g.setColor(143, 169, 188);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("PLAYER STATUS", 21, sy + 5, Graphics.TOP | Graphics.LEFT);
            g.setColor(242, 249, 252);
            g.drawString(status, 21, sy + 20, Graphics.TOP | Graphics.LEFT);

            // Three compact feature chips.
            int chipY = 253, chipW = (w - 28) / 3;
            String[] labels = {"MP4", "3GP", "URL"};
            for (int i = 0; i < labels.length; i++) {
                int x = 10 + i * (chipW + 4);
                g.setColor(19, 43, 59); g.fillRoundRect(x, chipY, chipW, 25, 6, 6);
                g.setColor(68, 204, 225);
                g.drawString(labels[i], x + chipW / 2, chipY + 7, Graphics.HCENTER | Graphics.TOP);
            }
            g.setColor(105, 132, 151);
            g.drawString("MENU: browse  |  open URL  |  library", w / 2, 286, Graphics.HCENTER | Graphics.TOP);
            g.setColor(45, 193, 221); g.fillRect(0, h - 4, w, 4);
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
                    if (q < tag.length() && (tag.charAt(q) == '"' || tag.charAt(q) == '\'')) {                        char quote = tag.charAt(q++);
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
                if (name.endsWith("/") || isMedia(name)) {
                    list.append(name, null); targets.addElement(path + name);
                }
            }
        } catch (Exception ex) {
            showError("Cannot browse this location. JSR-75 may be unavailable.\n" + ex.toString());
            return;
        } finally { if (dir != null) try { dir.close(); } catch (IOException ignored) { } }

        list.addCommand(new Command("Add to playlist", Command.SCREEN, 2));
        list.addCommand(new Command("Back", Command.BACK, 1));
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { showRoots(); return; }
                int i = list.getSelectedIndex();
                if ("Add to playlist".equals(c.getLabel())) {
                    if (i >= 0 && i < targets.size()) { String t = (String)targets.elementAt(i); if (!"..".equals(t) && !t.endsWith("/")) { addUnique(playlist, t); saveLibrary(); status = "Added to playlist"; home.repaint(); } }
                    return;
                }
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
    private boolean isAudio(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".mp3") || n.endsWith(".wav") || n.endsWith(".aac") ||
               n.endsWith(".amr") || n.endsWith(".mid") || n.endsWith(".midi");
    }
    private boolean isMedia(String name) { return isVideo(name) || isAudio(name); }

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

    private String mimeFromLocator(String locator) {
        if (locator == null) return null;
        String value = locator.toLowerCase();
        int q = value.indexOf('?'); if (q >= 0) value = value.substring(0, q);
        int h = value.indexOf('#'); if (h >= 0) value = value.substring(0, h);
        if (value.endsWith(".mp4") || value.endsWith(".m4v")) return "video/mp4";
        if (value.endsWith(".3gp")) return "video/3gpp";
        if (value.endsWith(".mp3")) return "audio/mpeg";
        if (value.endsWith(".wav")) return "audio/wav";
        if (value.endsWith(".aac")) return "audio/aac";
        if (value.endsWith(".amr")) return "audio/amr";
        if (value.endsWith(".mid") || value.endsWith(".midi")) return "audio/midi";
        return null;
    }

    private String cleanMimeType(String type, String locator) {
        if (type != null) {
            int semicolon = type.indexOf(';');
            if (semicolon >= 0) type = type.substring(0, semicolon);
            type = trim(type).toLowerCase();
            if (type.length() > 0 && !"application/octet-stream".equals(type) &&
                !"binary/octet-stream".equals(type)) return type;
        }
        return mimeFromLocator(locator);
    }

    /** Open HTTP media as a stream so MIME type is known even when the URL has query parameters. */
    private void createSourcePlayer(String locator) throws IOException, MediaException {
        activeMimeType = mimeFromLocator(locator);
        if (locator.startsWith("http://") || locator.startsWith("https://")) {
            String address = followRedirects(locator);
            streamConnection = (HttpConnection)Connector.open(address, Connector.READ, true);
            streamConnection.setRequestMethod(HttpConnection.GET);
            streamConnection.setRequestProperty("User-Agent", "NokiaHDPlayer/1.1");
            streamConnection.setRequestProperty("Accept", "video/mp4,video/3gpp,audio/*,*/*");
            int code = streamConnection.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            activeMimeType = cleanMimeType(streamConnection.getHeaderField("Content-Type"), address);
            if (activeMimeType == null)
                throw new IOException("The server did not provide a supported media type or file extension.");
            streamInput = streamConnection.openInputStream();
            player = Manager.createPlayer(streamInput, activeMimeType);
        } else {
            player = Manager.createPlayer(locator);
        }
    }

    /** Start playback using direct video output first; offer GUI output as a fallback. */
    private void play(String locator) {
        rememberPosition();
        currentLocator = locator;
        addUnique(playlist, locator);
        playlistIndex = indexOf(playlist, locator);
        addFront(history, locator, 20);
        savedLocator = locator;
        savedPosition = 0;
        saveLibrary();
        startPlayback(locator, true);
    }

    private void startPlayback(String locator, boolean useDirectVideo) {
        closePlayer();
        status = "Opening video...";
        home.repaint();
        try {
            createSourcePlayer(locator);
            player.realize();
            volumeControl = (VolumeControl)player.getControl("VolumeControl");
            if (volumeControl != null) {
                try { volumeControl.setLevel(volumeLevel); } catch (Exception ignored) { }
            }
            videoControl = (VideoControl)player.getControl("VideoControl");
            if (videoControl == null && (isAudio(locator) || (activeMimeType != null && activeMimeType.startsWith("audio/")))) {
                Form audio = new Form("Now playing");
                audio.append("CORE-STYLE AUDIO PLAYER");
                audio.append(shortName(locator));
                audio.append("Status: Playing");
                audio.append("Volume: " + volumeLevel + "%");
                audio.addCommand(new Command("Pause", Command.ITEM, 1));
                audio.addCommand(new Command("Volume +", Command.SCREEN, 2));
                audio.addCommand(new Command("Volume -", Command.SCREEN, 3));
                audio.addCommand(new Command("Bookmark", Command.ITEM, 4));
                audio.addCommand(new Command("Next", Command.ITEM, 5));
                audio.addCommand(new Command("Previous", Command.ITEM, 6));
                audio.addCommand(new Command("Stop", Command.STOP, 7));
                audio.addCommand(new Command("Home", Command.BACK, 8));
                audio.setCommandListener(new CommandListener() {
                    public void commandAction(Command c, Displayable d) { handlePlaybackCommand(c); }
                });
                directMode = false;
                display.setCurrent(audio);
                player.prefetch();
                player.start();
                paused = false;
                status = "Playing audio";
                home.repaint();
                saveLibrary();
                return;
            }
            if (videoControl == null)
                throw new MediaException("VideoControl unavailable: unsupported video codec or media type");

            if (useDirectVideo) {
                final VideoCanvas canvas = new VideoCanvas();
                videoControl.initDisplayMode(VideoControl.USE_DIRECT_VIDEO, canvas);
                canvas.addCommand(new Command("Pause", Command.ITEM, 1));
                canvas.addCommand(new Command("GUI view", Command.SCREEN, 2));
                canvas.addCommand(new Command("Bookmark", Command.ITEM, 3));
                canvas.addCommand(new Command("-30s", Command.ITEM, 4));
                canvas.addCommand(new Command("+30s", Command.ITEM, 5));
                canvas.addCommand(new Command("Next", Command.ITEM, 6));
                canvas.addCommand(new Command("Previous", Command.ITEM, 7));
                canvas.addCommand(new Command("Volume +", Command.SCREEN, 8));
                canvas.addCommand(new Command("Volume -", Command.SCREEN, 9));
                canvas.addCommand(new Command("Stop", Command.STOP, 10));
                canvas.addCommand(new Command("Home", Command.BACK, 11));
                canvas.setCommandListener(new CommandListener() {
                    public void commandAction(Command c, Displayable d) {
                        handlePlaybackCommand(c);
                    }
                });
                directMode = true;
                // Attach the Canvas first; activate video only after prefetch. 
                display.setCurrent(canvas);
            } else {
                Item video = (Item)videoControl.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, null);
                if (video == null) throw new MediaException("GUI video item unavailable");
                Form screen = new Form("Now playing");
                screen.append(video);
                screen.append("Output: GUI video component");
                screen.append("If this stays black, use Direct view.");
                screen.addCommand(new Command("Pause", Command.ITEM, 1));
                screen.addCommand(new Command("Direct view", Command.SCREEN, 2));
                screen.addCommand(new Command("Bookmark", Command.ITEM, 3));
                screen.addCommand(new Command("-30s", Command.ITEM, 4));
                screen.addCommand(new Command("+30s", Command.ITEM, 5));
                screen.addCommand(new Command("Next", Command.ITEM, 6));
                screen.addCommand(new Command("Previous", Command.ITEM, 7));
                screen.addCommand(new Command("Volume +", Command.SCREEN, 8));
                screen.addCommand(new Command("Volume -", Command.SCREEN, 9));
                screen.addCommand(new Command("Stop", Command.STOP, 10));
                screen.addCommand(new Command("Home", Command.BACK, 11));
                screen.setCommandListener(new CommandListener() {
                    public void commandAction(Command c, Displayable d) {
                        handlePlaybackCommand(c);
                    }
                });
                directMode = false;
                display.setCurrent(screen);
                // Explicitly show the GUI video item on firmware that does not
                // automatically reveal it when the Form becomes current.
                videoControl.setVisible(true);
            }

            player.prefetch();
            if (useDirectVideo) {
                boolean fullscreen = false;
                try {
                    videoControl.setDisplayFullScreen(true);
                    fullscreen = true;
                } catch (Exception ignored) { }
                if (!fullscreen) {
                    try {
                        videoControl.setDisplayLocation(0, 0);
                        int cw = home.getWidth(), ch = home.getHeight();
                        if (cw > 0 && ch > 0) videoControl.setDisplaySize(cw, ch);
                    } catch (Exception ignored) { }
                }
            }
            videoControl.setVisible(true);
            player.start();
            paused = false;
            status = "Playing";
            home.repaint();
            saveLibrary();
        } catch (Exception ex) {
            closePlayer();
            status = "Cannot play source";
            home.repaint();
            if (useDirectVideo) {
                // Some S60 firmware builds expose only the GUI video primitive.
                startPlayback(locator, false);
                return;
            }
            showError("Video output could not be initialized. " + linkHint(locator) +
                "\n\nDetails: " + ex.toString() +
                "\n\nIf sound works but the picture is black in both views, the file's video codec may not be supported by the phone.");
        }
    }

    private void handlePlaybackCommand(Command c) {
        String label = c.getLabel();
        int type = c.getCommandType();
        if ("Bookmark".equals(label)) { if (currentLocator != null) { addUnique(bookmarks, currentLocator); saveLibrary(); status = "Bookmarked"; home.repaint(); } return; }
        if ("-30s".equals(label)) { seekBy(-30000L); return; }
        if ("+30s".equals(label)) { seekBy(30000L); return; }
        if ("Next".equals(label)) { playPlaylist(playlistIndex + 1); return; }
        if ("Previous".equals(label)) { playPlaylist(playlistIndex - 1); return; }
        if ("Volume +".equals(label)) { changeVolume(10); return; }
        if ("Volume -".equals(label)) { changeVolume(-10); return; }
        if (type == Command.ITEM) {
            try {
                if (player == null) return;
                if (paused) { player.start(); paused = false; status = "Playing"; }
                else { rememberPosition(); player.stop(); paused = true; status = "Paused"; }
                home.repaint();
            } catch (Exception ex) { showError("Playback control failed: " + ex.toString()); }
        } else if (type == Command.SCREEN) {
            String locator = currentLocator;
            if (locator != null) { rememberPosition(); startPlayback(locator, !directMode); }
        } else if (type == Command.STOP || type == Command.BACK) {
            rememberPosition(); closePlayer(); currentLocator = null; status = "Stopped"; display.setCurrent(home); home.repaint(); saveLibrary();
        }
    }

    private void changeVolume(int delta) {
        if (volumeControl == null) { showError("Volume control is not available for this media."); return; }
        try {
            volumeLevel += delta;
            if (volumeLevel < 0) volumeLevel = 0;
            if (volumeLevel > 100) volumeLevel = 100;
            volumeLevel = volumeControl.setLevel(volumeLevel);
            status = "Volume: " + volumeLevel + "%";
            home.repaint();
        } catch (Exception ex) { showError("Could not change volume: " + ex.toString()); }
    }

    private void seekBy(long delta) {
        try {
            if (player == null) return;
            long duration = player.getDuration(), target = player.getMediaTime() + delta;
            if (target < 0) target = 0;
            if (duration > 0 && target > duration) target = duration;
            player.setMediaTime(target);
            status = "Position: " + (target / 1000000L) + " sec"; home.repaint();
        } catch (Exception ex) { showError("Seeking is not supported by this media: " + ex.toString()); }
    }

    private void playPlaylist(int index) {
        if (index < 0 || index >= playlist.size()) { showError("No more videos in the playlist."); return; }
        playlistIndex = index; play((String)playlist.elementAt(index));
    }

    private void showLibrary() {
        final List menu = new List("Video library", List.IMPLICIT);
        menu.append("Continue watching", null);
        menu.append("Playlist (" + playlist.size() + ")", null);
        menu.append("Bookmarks (" + bookmarks.size() + ")", null);
        menu.append("History (" + history.size() + ")", null);
        menu.addCommand(new Command("Back", Command.BACK, 1));
        menu.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { display.setCurrent(home); return; }
                int i = menu.getSelectedIndex();
                if (i == 0) {
                    if (savedLocator != null) { currentLocator = savedLocator; startPlayback(savedLocator, true); if (savedPosition > 0) try { player.setMediaTime(savedPosition); } catch (Exception ignored) { } }
                    else showError("There is no saved video yet.");
                } else if (i == 1) showSavedItems(playlist, "Playlist", true);
                else if (i == 2) showSavedItems(bookmarks, "Bookmarks", false);
                else if (i == 3) showSavedItems(history, "History", false);
            }
        });
        display.setCurrent(menu);
    }

    private void showSavedItems(final Vector items, String title, final boolean isPlaylist) {
        final List list = new List(title, List.IMPLICIT);
        for (int i = 0; i < items.size(); i++) list.append(shortName((String)items.elementAt(i)), null);
        list.addCommand(new Command("Remove", Command.SCREEN, 1));
        list.addCommand(new Command("Back", Command.BACK, 2));
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { showLibrary(); return; }
                int i = list.getSelectedIndex(); if (i < 0 || i >= items.size()) return;
                if ("Remove".equals(c.getLabel())) { items.removeElementAt(i); saveLibrary(); showSavedItems(items, "Library", isPlaylist); }
                else { if (isPlaylist) playlistIndex = i; play((String)items.elementAt(i)); }
            }
        });
        display.setCurrent(list);
    }

    private String shortName(String value) {
        int slash = value.lastIndexOf('/'); String name = slash >= 0 ? value.substring(slash + 1) : value;
        if (name.length() > 28) name = name.substring(0, 25) + "...";
        return name;
    }

    private int indexOf(Vector v, String value) { for (int i=0;i<v.size();i++) if (value.equals(v.elementAt(i))) return i; return -1; }
    private void addUnique(Vector v, String value) { if (value != null && indexOf(v, value) < 0) v.addElement(value); }
    private void addFront(Vector v, String value, int limit) { if (value == null) return; int old=indexOf(v,value); if(old>=0)v.removeElementAt(old); v.insertElementAt(value,0); while(v.size()>limit)v.removeElementAt(v.size()-1); }

    private void rememberPosition() {
        if (player != null && currentLocator != null) {
            try { long p = player.getMediaTime(); if (p >= 0) { savedLocator = currentLocator; savedPosition = p; saveLibrary(); } } catch (Exception ignored) { }
        }
    }

    private String encodeVector(Vector v) {
        StringBuffer b = new StringBuffer();
        for (int i=0;i<v.size();i++) { if(i>0)b.append("\n"); b.append(((String)v.elementAt(i)).replace('\n',' ')); }
        return b.toString();
    }
    private void decodeVector(Vector v, String data) {
        v.removeAllElements(); int p=0;
        while(p<data.length()) { int e=data.indexOf('\n',p); if(e<0)e=data.length(); if(e>p)v.addElement(data.substring(p,e)); p=e+1; }
    }

    private void loadLibrary() {
        RecordStore rs=null;
        try {
            rs=RecordStore.openRecordStore("NokiaHDLib",true);
            if(rs.getNumRecords()>0) {
                String all=new String(rs.getRecord(1),"UTF-8");
                int a=all.indexOf('\u0001'), b=all.indexOf('\u0001',a+1), c=all.indexOf('\u0001',b+1), d=all.indexOf('\u0001',c+1);
                if(a>=0&&b>=0&&c>=0&&d>=0) {
                    savedLocator=all.substring(0,a);
                    try { savedPosition=Long.parseLong(all.substring(a+1,b)); } catch(Exception ignored) { }
                    decodeVector(history,all.substring(b+1,c)); decodeVector(bookmarks,all.substring(c+1,d)); decodeVector(playlist,all.substring(d+1));
                }
            }
        } catch(Exception ignored) { } finally { if(rs!=null)try{rs.closeRecordStore();}catch(Exception ignored){} }
    }

    private void saveLibrary() {
        RecordStore rs=null;
        try {
            String data=(savedLocator==null?"":savedLocator)+"\u0001"+savedPosition+"\u0001"+encodeVector(history)+"\u0001"+encodeVector(bookmarks)+"\u0001"+encodeVector(playlist);
            byte[] bytes=data.getBytes("UTF-8"); rs=RecordStore.openRecordStore("NokiaHDLib",true);
            if(rs.getNumRecords()==0)rs.addRecord(bytes,0,bytes.length); else rs.setRecord(1,bytes,0,bytes.length);
        } catch(Exception ignored) { } finally { if(rs!=null)try{rs.closeRecordStore();}catch(Exception ignored){} }
    }

    /** Direct-video surface for devices whose JSR-135 implementation supports it. */
    private final class VideoCanvas extends Canvas {
        protected void paint(Graphics g) {
            // Keep the Canvas transparent for S60 hardware video overlays.
        }
    }

    private void closePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            try { player.close(); } catch (Exception ignored) { }
            player = null;
        }
        videoControl = null;
        volumeControl = null;
        if (streamInput != null) {
            try { streamInput.close(); } catch (IOException ignored) { }
            streamInput = null;
        }
        if (streamConnection != null) {
            try { streamConnection.close(); } catch (IOException ignored) { }
            streamConnection = null;
        }
        activeMimeType = null;
        paused = false;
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