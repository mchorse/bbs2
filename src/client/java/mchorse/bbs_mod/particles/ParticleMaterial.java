package mchorse.bbs_mod.particles;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import mchorse.bbs_mod.graphics.BBSRenderContext;

public enum ParticleMaterial
{
	OPAQUE("particles_opaque"), ALPHA("particles_alpha"), BLEND("particles_blend");

	public final String id;

	public static ParticleMaterial fromString(String material)
	{
		for (ParticleMaterial mat : values())
		{
			if (mat.id.equals(material))
			{
				return mat;
			}
		}

		return OPAQUE;
	}

	private ParticleMaterial(String id)
	{
		this.id = id;
	}

	/**
	 * Configure the blend state for this material right before the particles are drawn. Only
	 * {@link #BLEND} composites the particle's alpha into the scene; {@link #OPAQUE} and
	 * {@link #ALPHA} (alpha-tested cutout, handled by the particle shader's discard) draw
	 * without blending.
	 */
	public void setup()
	{
		BBSRenderContext.current().setBlend(this == BLEND ? BlendFunction.TRANSLUCENT : null);
	}
}
