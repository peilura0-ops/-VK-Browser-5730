import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.media.*;
import javax.microedition.media.control.*;
import javax.microedition.io.*;
import javax.microedition.io.file.*;
import java.io.*;
import java.util.*;

/** Nokia HD Player - compact dark UI for S60 / MIDP 2.0. */
public final class NokiaHDPlayer extends MIDlet implements CommandListener {
    private final Display display = Display.getDisplay(this);
    private HomeScreen home;
    private String status = "Ready";
    private final Command open = new Command("Open video", Command.SCREEN, 1);
    private final Command exit = new Command("Exit", Command.EXIT, 3);
    private Player player;

    public NokiaHDPlayer() { home = new HomeScreen(); }

    protected void startApp() { display.setCurrent(home); }
    protected void pauseApp() { }
    protected void destroyApp(boolean unconditional) { closePlayer(); }

    public void commandAction(Command c, Displayable d) {
        if (c == open) showRoots();
        else if (c == exit) { closePlayer(); notifyDestroyed(); }
    }

    private final class HomeScreen extends Canvas {
        HomeScreen() {
            addCommand(open);
            addCommand(exit);
            setCommandListener(NokiaHDPlayer.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(12, 19, 29); g.fillRect(0, 0, w, h);
            g.setColor(20, 32, 46); g.fillRect(0, 0, w, 42);
            g.setColor(45, 190, 220); g.fillRect(0, 40, w, 2);
            g.setColor(245, 249, 252);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString("NOKIA HD PLAYER", 10, 9, Graphics.TOP | Graphics.LEFT);
            g.setColor(145, 164, 180);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("VIDEO PLAYER  /  S60 EDITION", 10, 27, Graphics.TOP | Graphics.LEFT);

            int cardY = 62;
            g.setColor(25, 39, 55); g.fillRoundRect(8, cardY, w - 16, 105, 9, 9);
            g.setColor(45, 190, 220); g.fillRoundRect(18, cardY + 13, 43, 43, 8, 8);
            g.setColor(255, 255, 255);
            int[] px = {34, 34, 47}; int[] py = {cardY + 23, cardY + 46, cardY + 34};
            g.fillTriangle(px[0], py[0], px[1], py[1], px[2], py[2]);
            g.setColor(245, 249, 252);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString("Your videos", 72, cardY + 15, Graphics.TOP | Graphics.LEFT);
            g.setColor(165, 184, 199);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("MP4  /  3GP  /  M4V", 72, cardY + 38, Graphics.TOP | Graphics.LEFT);
            g.drawString("Browse phone or memory card", 18, cardY + 75, Graphics.TOP | Graphics.LEFT);

            g.setColor(20, 32, 46); g.fillRoundRect(8, 180, w - 16, 48, 8, 8);
            g.setColor(45, 190, 220); g.fillRect(8, 180, 3, 48);
            g.setColor(145, 164, 180);
            g.drawString("PLAYER STATUS", 19, 187, Graphics.TOP | Graphics.LEFT);
            g.setColor(235, 243, 248);
            g.drawString(status, 19, 204, Graphics.TOP | Graphics.LEFT);

            int infoY = 240;
            g.setColor(120, 143, 162);
            g.drawString("Designed for Nokia 5730", 10, infoY, Graphics.TOP | Graphics.LEFT);
            g.drawString("Use Options > Open video", 10, infoY + 16, Graphics.TOP | Graphics.LEFT);
            g.setColor(45, 190, 220); g.fillRect(0, h - 4, w, 4);
        }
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
        } catch (Exception ex) { showError("Cannot browse this location. JSR-75 may be unavailable.\n" + ex.toString()); return; }
        finally { if (dir != null) try { dir.close(); } catch (IOException ignored) { } }
        list.addCommand(new Command("Back", Command.BACK, 1));
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { showRoots(); return; }
                int i = list.getSelectedIndex();
                if (i < 0 || i >= targets.size()) return;
                String target = (String)targets.elementAt(i);
                if ("..".equals(target)) { String p = parent(path); if (p == null) showRoots(); else browse(p); }
                else if (target.endsWith("/")) browse(target);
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

    private void play(String url) {
        closePlayer(); status = "Opening video..."; home.repaint();
        try {
            player = Manager.createPlayer(url);
            player.realize();
            VideoControl vc = (VideoControl)player.getControl("VideoControl");
            if (vc == null) throw new MediaException("VideoControl is unavailable");
            Item video = (Item)vc.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, null);
            if (video == null) throw new MediaException("Video display is unavailable");
            Form screen = new Form("Now playing");
            screen.append(video);
            screen.addCommand(new Command("Stop", Command.STOP, 1));
            screen.addCommand(exit);
            screen.setCommandListener(new CommandListener() {
                public void commandAction(Command c, Displayable d) {
                    if (c.getCommandType() == Command.STOP) { closePlayer(); status = "Stopped"; display.setCurrent(home); home.repaint(); }
                    else if (c == exit) { closePlayer(); notifyDestroyed(); }
                }
            });
            vc.setDisplayFullScreen(true);
            player.prefetch(); player.start();
            status = "Playing"; display.setCurrent(screen);
        } catch (Exception ex) {
            closePlayer(); status = "Cannot play this file"; home.repaint();
            showError("The phone could not play this file. Try a lower-resolution MP4/3GP.\n\n" + ex.toString());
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