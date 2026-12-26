package dev.nyxclient.compat;

public record DepthStencilState(CompareOp test, boolean write, float scale, float bias) {
	public DepthStencilState(CompareOp test, boolean write) {
		this(test, write, 0, 0);
	}
}
