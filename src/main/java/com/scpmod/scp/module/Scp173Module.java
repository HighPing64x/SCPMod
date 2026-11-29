package com.scpmod.scp.module;

import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;

/** SCP-173「雕像」：Euclid，被注视时冻结、无人注视时高速逼近并折断颈部。 */
public final class Scp173Module implements ScpModule {
	@Override
	public String id() {
		return ScpIds.SCP_173;
	}

	@Override
	public String classification() {
		return "Euclid";
	}

	@Override
	public int threat() {
		return 3;
	}

	// 行为由 AnomalyController 驱动（框架级 tick），不是可携带道具，故无战利品。
}
