package com.obscure.blueprintui.client.renderer.args;

import com.obscure.blueprintui.client.renderer.abstracts.WidgetArgs;

public class ContainerArgs extends WidgetArgs<ContainerArgs>
{
    /* BUILDER */

    private ContainerArgs() { super(); }

    public static ContainerArgs builder() { return new ContainerArgs(); }
}
