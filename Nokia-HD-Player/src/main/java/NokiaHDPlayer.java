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
    private final Command exit = new Command("Exit", Command.EXIT, 3);
    private Player player;

    public NokiaHDPlayer() { home = new HomeScreen(); }

    protected void startApp() { display.setCurrent(home); }
    protected void pauseApp() { }
    protected void destroyApp(boolean unconditional) { closePlayer(); }

    public void commandAction(Command c, Displayable d) {
        if (c == open) showRoots();
        else if (c == openUrl) showUrlInput();
        else if (c == exit) { closePlayer(); notifyDestroyed(); }
    }

    /** Main screen doubles as the app's illustrated cover. */
    private final class HomeScreen extends Canvas {
        HomeScreen() {
            addCommand(open);
            addCommand(openUrl);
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
            vc.setDisplayFullScreen(true);
            player.prefetch();
            player.start();
            status = "Playing";
            display.setCurrent(screen);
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