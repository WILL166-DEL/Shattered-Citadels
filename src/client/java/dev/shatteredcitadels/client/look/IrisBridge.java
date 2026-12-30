package dev.shatteredcitadels.client.look;

import java.lang.reflect.Method;

/** Asks Iris whether a shader pack is on, without needing Iris to build or run the mod. */
final class IrisBridge {
	private static Object api;
	private static Method inUse;

	static {
		try {
			Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			api = type.getMethod("getInstance").invoke(null);
			inUse = type.getMethod("isShaderPackInUse");
		} catch (ReflectiveOperationException | LinkageError e) {
			api = null;
		}
	}

	private IrisBridge() {
	}

	static boolean isPackActive() {
		try {
			return api != null && (boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}
}
