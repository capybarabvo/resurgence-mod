package com.resurgence.client.media;

import com.resurgence.ResurgenceClient;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** The file dialog of the system. */
public final class FilePicker {
    private FilePicker() {}

    private static final String[] TYPES = {"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp", "*.mp4", "*.mov", "*.m4v"};
    private static final AtomicBoolean open = new AtomicBoolean();

    /** Calls back on the render thread with the path, or not at all if the player cancels. */
    public static void open(String title, Consumer<String> chosen) {
        if (!open.compareAndSet(false, true)) {
            return;
        }
        Runnable dialog = () -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer types = stack.mallocPointer(TYPES.length);
                for (String type : TYPES) {
                    types.put(stack.UTF8(type));
                }
                String file = TinyFileDialogs.tinyfd_openFileDialog(title, "", types.flip(), "Pictures and videos", false);
                if (file != null) {
                    Minecraft.getInstance().execute(() -> chosen.accept(file));
                }
            } catch (RuntimeException | LinkageError e) {
                ResurgenceClient.LOGGER.warn("No file dialog", e);
            } finally {
                open.set(false);
            }
        };
        if (System.getProperty("os.name", "").toLowerCase().contains("mac")) {
            dialog.run(); // macOS only allows windows on the main thread
        } else {
            Thread t = new Thread(dialog, "resurgence-file-dialog"); // the game goes on behind it
            t.setDaemon(true);
            t.start();
        }
    }
}
