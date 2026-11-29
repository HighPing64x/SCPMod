package com.scpmod.scp.module;

import com.scpmod.event.Scp3001Restrictions;
import com.scpmod.event.Scp3001Ticker;
import com.scpmod.scp.ScpIds;
import com.scpmod.scp.ScpModule;
import com.scpmod.util.TickedHandler;

import java.util.List;

/** SCP-3001「红实体现实」：Euclid，自定义维度 + 休谟稀释 + 禁建造 + 找虫洞返回。 */
public final class Scp3001Module implements ScpModule {
	@Override
	public String id() {
		return ScpIds.SCP_3001;
	}

	@Override
	public String classification() {
		return "Euclid";
	}

	@Override
	public int threat() {
		return 3;
	}

	@Override
	public void registerEvents() {
		Scp3001Restrictions.register();
	}

	@Override
	public List<TickedHandler> tickers() {
		return List.of(new Scp3001Ticker());
	}

	// 维度内的「物质」不是可携带道具，故无战利品。
}
