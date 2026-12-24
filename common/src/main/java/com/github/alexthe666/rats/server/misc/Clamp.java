package com.github.alexthe666.rats.server.misc;

/** 26.4 removed Mth.clamp; Math.clamp throws when min is over max (an empty list's last index), this gives min as before */
public final class Clamp {
	private Clamp() {
	}

	public static int clamp(int value, int min, int max) {
		return value < min ? min : Math.min(value, max);
	}

	public static float clamp(float value, float min, float max) {
		return value < min ? min : Math.min(value, max);
	}

	public static double clamp(double value, double min, double max) {
		return value < min ? min : Math.min(value, max);
	}
}
