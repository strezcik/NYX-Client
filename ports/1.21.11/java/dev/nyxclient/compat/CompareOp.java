package dev.nyxclient.compat;

import com.mojang.blaze3d.platform.DepthTestFunction;

public enum CompareOp {
	LESS_THAN_OR_EQUAL(DepthTestFunction.LEQUAL_DEPTH_TEST), ALWAYS_PASS(DepthTestFunction.NO_DEPTH_TEST);

	final DepthTestFunction old;

	CompareOp(DepthTestFunction old) {
		this.old = old;
	}
}
