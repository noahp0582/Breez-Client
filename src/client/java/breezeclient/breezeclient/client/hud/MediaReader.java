package breezeclient.breezeclient.client.hud;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads the song the Spotify desktop app is playing from the Windows media session (title, artist, position, album art)
 * through a small PowerShell loop, and keeps the album art as a texture plus a color taken from it.
 */
public final class MediaReader {
	public record Track(String title, String artist, boolean playing, long posMs, long durMs, long atMs, String artPath) {
		/** Position now, moving on while the song plays. */
		public long position() {
			long p = posMs + (playing ? System.currentTimeMillis() - atMs : 0);
			return durMs > 0 ? Math.max(0, Math.min(durMs, p)) : Math.max(0, p);
		}
	}

	public static final int ART = 64;
	private static final Identifier ART_ID = Identifier.fromNamespaceAndPath("breez-client", "media_art");

	private static volatile Track track;
	private static volatile boolean running;
	private static volatile int artColor = 0xFF8A8A92;
	private static volatile boolean hasArt;
	private static Process process;
	private static String loadedArt = "";
	private static DynamicTexture texture;

	private MediaReader() {}

	public static Track track() { return track; }

	public static boolean hasArt() { return hasArt; }

	public static Identifier artTexture() { return ART_ID; }

	/** Main color of the album art (ARGB); grey until a cover is loaded. */
	public static int artColor() { return artColor; }

	public static boolean supported() { return System.getProperty("os.name", "").toLowerCase().contains("win"); }

	public static synchronized void start() {
		if (running || !supported()) return;
		running = true;
		Thread t = new Thread(MediaReader::loop, "Breez-Media");
		t.setDaemon(true);
		t.start();
	}

	public static synchronized void stop() {
		running = false;
		if (process != null) process.destroy();
		process = null;
		track = null;
	}

	private static void loop() {
		try {
			Path dir = Files.createTempDirectory("breez-media");
			Path script = dir.resolve("media.ps1");
			try (InputStream in = MediaReader.class.getResourceAsStream("/assets/breez-client/media.ps1")) {
				if (in == null) return;
				Files.write(script, in.readAllBytes());
			}
			Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.toString(),
				"-ThumbDir", dir.toString(), "-ParentPid", String.valueOf(ProcessHandle.current().pid()))
				.redirectErrorStream(true).start();
			synchronized (MediaReader.class) {
				if (!running) {
					p.destroy();
					return;
				}
				process = p;
			}
			try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
				String line;
				while (running && (line = r.readLine()) != null) handle(line);
			}
		} catch (Exception ignored) {
			// no PowerShell or no media session: the HUD falls back to the plain text line
		} finally {
			running = false;
			track = null;
		}
	}

	private static void handle(String line) {
		if (line.equals("NONE")) {
			track = null;
			return;
		}
		String[] f = line.split("\t", -1);
		if (f.length < 5) return; // ERR / THUMBERR lines
		try {
			boolean playing = Integer.parseInt(f[2].trim()) == 4;
			String art = f.length > 5 ? f[5].trim() : "";
			Track t = new Track(f[0], f[1], playing, Long.parseLong(f[3].trim()), Long.parseLong(f[4].trim()), System.currentTimeMillis(), art);
			track = t;
			if (!art.isEmpty() && !art.equals(loadedArt)) {
				loadedArt = art;
				loadArt(art);
			}
		} catch (NumberFormatException ignored) {
			// half-written line
		}
	}

	private static void loadArt(String path) {
		try {
			BufferedImage src = ImageIO.read(new File(path));
			if (src == null) return;
			BufferedImage img = new BufferedImage(ART, ART, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = img.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(src, 0, 0, ART, ART, null);
			g.dispose();
			int color = dominant(img);
			int[] px = img.getRGB(0, 0, ART, ART, null, 0, ART);
			new File(path).delete();
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> {
				NativeImage ni = new NativeImage(ART, ART, false);
				for (int y = 0; y < ART; y++) for (int x = 0; x < ART; x++) ni.setPixel(x, y, px[y * ART + x] | 0xFF000000);
				if (texture != null) {
					texture.setPixels(ni);
					texture.upload();
				} else {
					texture = new DynamicTexture(() -> "breez media art", ni);
					mc.getTextureManager().register(ART_ID, texture);
				}
				artColor = color;
				hasArt = true;
			});
		} catch (Exception ignored) {
			// unreadable cover: keep the old one
		}
	}

	/** The most colorful part of the cover: pixels count more the more saturated and bright they are. */
	static int dominant(BufferedImage img) {
		double r = 0, g = 0, b = 0, wsum = 0;
		float[] hsb = new float[3];
		for (int y = 0; y < img.getHeight(); y += 2) {
			for (int x = 0; x < img.getWidth(); x += 2) {
				int c = img.getRGB(x, y);
				Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, hsb);
				double w = 0.05 + hsb[1] * hsb[1] * (0.3 + hsb[2]);
				r += ((c >> 16) & 255) * w;
				g += ((c >> 8) & 255) * w;
				b += (c & 255) * w;
				wsum += w;
			}
		}
		if (wsum <= 0) return 0xFF8A8A92;
		Color.RGBtoHSB((int) (r / wsum), (int) (g / wsum), (int) (b / wsum), hsb);
		hsb[1] = Math.max(hsb[1], 0.0f) < 0.12f ? hsb[1] : Math.min(1f, hsb[1] * 1.15f);
		hsb[2] = Math.max(0.55f, hsb[2]);
		return 0xFF000000 | (Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF);
	}
}
