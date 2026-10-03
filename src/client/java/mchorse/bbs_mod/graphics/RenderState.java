package mchorse.bbs_mod.graphics;

public final class RenderState implements AutoCloseable
{
    private final BBSRenderContext context;
    private final BBSRenderContext.State state;
    private boolean closed;

    public RenderState()
    {
        this.context = BBSRenderContext.current();
        this.state = this.context.pushState();
    }

    @Override
    public void close()
    {
        if (!this.closed)
        {
            this.context.popState(this.state);
            this.closed = true;
        }
    }
}
