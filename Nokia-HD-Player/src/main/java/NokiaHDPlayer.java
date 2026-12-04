import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.media.*;
import javax.microedition.media.control.*;
import javax.microedition.io.*;
import javax.microedition.io.file.*;
import java.io.*;
import java.util.*;

/** Nokia HD Player: playback is delegated to the handset's JSR-135 engine. */
public final class NokiaHDPlayer extends MIDlet implements CommandListener {
    private final Display display = Display.getDisplay(this);
    private Form home;
    private StringItem status;
    private final Command open = new Command("Open video", Command.SCREEN, 1);
    private final Command stop = new Command("Stop", Command.SCREEN, 2);
    private final Command exit = new Command("Exit", Command.EXIT, 3);
    private Player player;

    public NokiaHDPlayer() {
        home = new Form("Nokia HD Player");
        home.append("MP4 / 3GP player for Nokia S60\n");
        home.append("Choose a video from phone memory or memory card.\n\n");
        home.append("1080p file selection is supported, but playback depends on the phone's codecs and processing power.\n\n");
        status = new StringItem("Status: ", "Ready");
        home.append(status);
        home.addCommand(open);
        home.addCommand(stop);
        home.addCommand(exit);
        home.setCommandListener(this);
    }

    protected void startApp() { display.setCurrent(home); }
    protected void pauseApp() { }
    protected void destroyApp(boolean unconditional) { closePlayer(); }

    public void commandAction(Command c, Displayable d) {
        if (c == open) showRoots();
        else if (c == stop) { closePlayer(); status.setText("Stopped"); display.setCurrent(home); }
        else if (c == exit) { closePlayer(); notifyDestroyed(); }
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
        list.append("[ parent folder ]", null);
        targets.addElement("..");
        FileConnection dir = null;
        try {
            dir = (FileConnection)Connector.open(path, Connector.READ);
            Enumeration e = dir.list();
            while (e.hasMoreElements()) {
                String name = (String)e.nextElement();
                if (name.endsWith("/") || isVideo(name)) {
                    list.append(name, null);
                    targets.addElement(path + name);
                }
            }
        } catch (Exception ex) {
            showError("Cannot browse this location. The phone must support JSR-75 FileConnection.\n" + ex.toString());
            return;
        } finally {
            if (dir != null) try { dir.close(); } catch (IOException ignored) { }
        }
        list.addCommand(new Command("Back", Command.BACK, 1));
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c.getCommandType() == Command.BACK) { showRoots(); return; }
                int i = list.getSelectedIndex();
                if (i < 0 || i >= targets.size()) return;
                String target = (String)targets.elementAt(i);
                if ("..".equals(target)) {
                    String parent = parent(path);
                    if (parent == null) showRoots(); else browse(parent);
                } else if (target.endsWith("/")) browse(target);
                else play(target);
            }
        });
        display.setCurrent(list);
    }

    private String parent(String path) {
        if (path == null || path.length() < 12) return null;
        int end = path.length() - 2;
        int slash = path.lastIndexOf('/', end);
        if (slash < 9) return null;
        return path.substring(0, slash + 1);
    }

    private boolean isVideo(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".mp4") || n.endsWith(".3gp") || n.endsWith(".m4v");
    }

    private void play(String url) {
        closePlayer();
        status.setText("Opening: " + url);
        try {
            player = Manager.createPlayer(url);
            player.realize();
            VideoControl vc = (VideoControl)player.getControl("VideoControl");
            if (vc == null) throw new MediaException("VideoControl is unavailable");
            Item video = (Item)vc.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, null);
            if (video == null) throw new MediaException("Video display is unavailable");
            Form screen = new Form("Playing");
            screen.append(video);
            screen.addCommand(stop);
            screen.addCommand(exit);
            screen.setCommandListener(this);
            vc.setDisplayFullScreen(true);
            player.prefetch();
            player.start();
            display.setCurrent(screen);
        } catch (Exception ex) {
            closePlayer();
            showError("The handset could not play this file. Try a lower-resolution MP4/3GP with a modest bitrate.\n\n" + ex.toString());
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
