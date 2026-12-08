package breezeclient.breezeclient.core.settings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A list of block ids where every block has its own on/off switch and its own color (the alpha channel is its opacity). */
public class BlockEntriesSetting extends Setting<List<BlockEntriesSetting.Entry>> {
	public static final class Entry {
		public final String id;
		public boolean enabled;
		public final ColorSetting color;

		public Entry(String id, boolean enabled, int argb) {
			this.id = id;
			this.enabled = enabled;
			this.color = new ColorSetting("Color", argb);
		}

		/** Opacity 0..1 (alpha of the color). */
		public double opacity() { return ((color.get() >>> 24) & 0xFF) / 255.0; }

		public void setOpacity(double o) {
			int a = (int) Math.round(Math.max(0.05, Math.min(1.0, o)) * 255);
			color.set((a << 24) | (color.get() & 0xFFFFFF));
		}

		Entry copy() { return new Entry(id, enabled, color.get()); }
	}

	private static final int[] PALETTE = {0xFF33DDFF, 0xFFFF9A1F, 0xFF55FF55, 0xFFFF4F8B, 0xFFC4A8F0, 0xFFFFE14D, 0xFF4F8BFF, 0xFFFF5555};

	public BlockEntriesSetting(String name, List<Entry> def) {
		super(name, copyOf(def));
		this.value = copyOf(defaultValue());
	}

	private static List<Entry> copyOf(List<Entry> in) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : in) out.add(e.copy());
		return out;
	}

	public static String normalize(String id) {
		String l = id.trim().toLowerCase(Locale.ROOT);
		return l.contains(":") || l.isEmpty() ? l : "minecraft:" + l;
	}

	public Entry find(String id) {
		String n = normalize(id);
		for (Entry e : value) if (e.id.equals(n)) return e;
		return null;
	}

	/** Adds a block with the next free palette color; false when it is already in the list. */
	public boolean add(String id) {
		String n = normalize(id);
		if (n.isEmpty() || find(n) != null) return false;
		value.add(new Entry(n, true, PALETTE[value.size() % PALETTE.length]));
		return true;
	}

	public boolean remove(String id) {
		Entry e = find(id);
		return e != null && value.remove(e);
	}

	/** Changes when blocks are added, removed or switched on or off, but not when only colors change. */
	public String signature() {
		StringBuilder sb = new StringBuilder();
		for (Entry e : value) sb.append(e.enabled ? '+' : '-').append(e.id).append(';');
		return sb.toString();
	}

	@Override public void set(List<Entry> v) { value = copyOf(v); }

	@Override public void reset() { value = copyOf(defaultValue()); }

	@Override public boolean isDefault() { return toJson().equals(copyJson(defaultValue())); }

	private static JsonArray copyJson(List<Entry> l) {
		JsonArray a = new JsonArray();
		for (Entry e : l) a.add(json(e));
		return a;
	}

	private static JsonObject json(Entry e) {
		JsonObject o = new JsonObject();
		o.addProperty("id", e.id);
		o.addProperty("enabled", e.enabled);
		o.addProperty("color", e.color.get());
		return o;
	}

	@Override public JsonElement toJson() { return copyJson(value); }

	/** Accepts the new object form and the old plain list of ids; bad entries are skipped. */
	@Override
	public void fromJson(JsonElement e) {
		if (e == null || !e.isJsonArray()) return;
		List<Entry> out = new ArrayList<>();
		for (JsonElement el : e.getAsJsonArray()) {
			try {
				if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
					String id = normalize(el.getAsString());
					if (!id.isEmpty() && out.stream().noneMatch(x -> x.id.equals(id))) out.add(new Entry(id, true, PALETTE[out.size() % PALETTE.length]));
				} else if (el.isJsonObject()) {
					JsonObject o = el.getAsJsonObject();
					String id = normalize(o.get("id").getAsString());
					boolean en = !o.has("enabled") || o.get("enabled").getAsBoolean();
					int c = o.has("color") ? o.get("color").getAsInt() : PALETTE[out.size() % PALETTE.length];
					if (!id.isEmpty() && out.stream().noneMatch(x -> x.id.equals(id))) out.add(new Entry(id, en, c));
				}
			} catch (RuntimeException ignored) {
				// skip a malformed entry
			}
		}
		value = out;
	}
}
