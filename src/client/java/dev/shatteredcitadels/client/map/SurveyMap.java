package dev.shatteredcitadels.client.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import dev.shatteredcitadels.map.LandTile;
import dev.shatteredcitadels.map.WorldSurvey;

/** Land that was never visited, as worked out by the server. Asks for what the map wants to show, middle first. */
public final class SurveyMap {
	private record Key(int step, long tile) {
	}

	private static final int SIDE = WorldSurvey.SIDE;
	private static final int MAX_TILES = 6000;
	private static final int AT_ONCE = 96;
	private static final long PATIENCE = 60_000;

	private static final Map<Key, LandTile> TILES = new LinkedHashMap<>(256, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, LandTile> eldest) {
			return size() > MAX_TILES;
		}
	};
	/** Asked for, and when. */
	private static final Map<Key, Long> PENDING = new HashMap<>();
	private static final Map<Key, Double> WANTED = new HashMap<>();
	private static @Nullable Identifier dimension;

	private SurveyMap() {
	}

	public static void tick(Minecraft client) {
		if (client.level == null || client.player == null) {
			return;
		}

		Identifier here = client.level.dimension().identifier();

		if (!here.equals(dimension)) {
			reset();
			dimension = here;
		}

		if (WANTED.isEmpty() || !ClientPlayNetworking.canSend(WorldSurvey.Request.TYPE)) {
			WANTED.clear();
			return;
		}

		long now = System.currentTimeMillis();
		PENDING.values().removeIf(since -> now - since > PATIENCE);
		List<Map.Entry<Key, Double>> order = new ArrayList<>(WANTED.entrySet());
		WANTED.clear();
		order.sort(Comparator.comparingDouble(Map.Entry::getValue));
		Map<Integer, List<Long>> requests = new HashMap<>();

		for (Map.Entry<Key, Double> entry : order) {
			Key key = entry.getKey();

			if (PENDING.size() >= AT_ONCE) {
				break;
			}

			if (!TILES.containsKey(key) && PENDING.putIfAbsent(key, now) == null) {
				requests.computeIfAbsent(key.step, step -> new ArrayList<>()).add(key.tile);
			}
		}

		requests.forEach((step, tiles) -> ClientPlayNetworking.send(new WorldSurvey.Request(step, tiles)));
	}

	public static void receive(WorldSurvey.Answer answer) {
		if (answer.dimension().equals(dimension)) {
			Key key = new Key(answer.step(), answer.tile());
			PENDING.remove(key);
			TILES.put(key, answer.land());
			MapScanner.revision++;
		}
	}

	static @Nullable LandTile tile(int step, int tileX, int tileZ) {
		return TILES.get(new Key(step, WorldSurvey.key(tileX, tileZ)));
	}

	static void want(int step, int tileX, int tileZ, double distance) {
		WANTED.merge(new Key(step, WorldSurvey.key(tileX, tileZ)), distance, Math::min);
	}

	public static void reset() {
		TILES.clear();
		PENDING.clear();
		WANTED.clear();
		dimension = null;
		MapScanner.revision++;
	}

	public static int size() {
		return TILES.size();
	}

	public static boolean isWaiting() {
		return !PENDING.isEmpty() || !WANTED.isEmpty();
	}

	/** For the test: how many blocks the calculated land lies above or below the real one, on average, and the average error. */
	public static double[] compare() {
		double sum = 0;
		double error = 0;
		int count = 0;

		for (Map.Entry<Key, LandTile> entry : TILES.entrySet()) {
			int step = entry.getKey().step;
			int startX = (int) (entry.getKey().tile >> 32) * SIDE * step;
			int startZ = (int) entry.getKey().tile * SIDE * step;

			for (int i = 0; i < SIDE * SIDE; i++) {
				int real = MapScanner.heightAt(startX + i % SIDE * step + step / 2, startZ + i / SIDE * step + step / 2);

				if (real != Integer.MIN_VALUE) {
					int difference = entry.getValue().height()[i] - real;
					sum += difference;
					error += Math.abs(difference);
					count++;
				}
			}
		}

		return new double[] {count, sum / Math.max(1, count), error / Math.max(1, count)};
	}
}
