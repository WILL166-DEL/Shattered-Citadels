package dev.shatteredcitadels.boss;

import java.util.ArrayList;
import java.util.List;

/** Small delayed steps of an attack, such as "strike here in 20 ticks". Forgotten when the boss unloads. */
public final class Scheduler {
	private record Task(int due, Runnable step) {
	}

	private final List<Task> tasks = new ArrayList<>();
	private int now;

	public void in(int ticks, Runnable step) {
		tasks.add(new Task(now + ticks, step));
	}

	public void tick() {
		now++;

		for (Task task : List.copyOf(tasks)) {
			if (task.due <= now) {
				tasks.remove(task);
				task.step.run();
			}
		}
	}

	public void clear() {
		tasks.clear();
	}
}
