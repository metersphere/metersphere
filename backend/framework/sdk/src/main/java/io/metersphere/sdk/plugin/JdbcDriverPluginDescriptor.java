package io.metersphere.sdk.plugin;

import org.pf4j.DefaultPluginDescriptor;

/**
 * @author jainxing
 * 由于 DefaultPluginDescriptor 中的 set 方法是 protected 的，JdbcDriverPluginDescriptorFinder 无法访问
 * 这里重写一下，让相同包名下的 JdbcDriverPluginDescriptorFinder 可以访问
 */
public class JdbcDriverPluginDescriptor extends DefaultPluginDescriptor {

    @Override
    protected DefaultPluginDescriptor setPluginId(String pluginId) {
        return super.setPluginId(pluginId);
    }

    @Override
    protected DefaultPluginDescriptor setPluginDescription(String pluginDescription) {
        return super.setPluginDescription(pluginDescription);
    }

    @Override
    protected DefaultPluginDescriptor setPluginClass(String pluginClassName) {
        return super.setPluginClass(pluginClassName);
    }

    @Override
    protected DefaultPluginDescriptor setPluginVersion(String version) {
        return super.setPluginVersion(version);
    }

    @Override
    protected DefaultPluginDescriptor setProvider(String provider) {
        return super.setProvider(provider);
    }

    @Override
    protected DefaultPluginDescriptor setDependencies(String dependencies) {
        return super.setDependencies(dependencies);
    }

    @Override
    protected DefaultPluginDescriptor setRequires(String requires) {
        return super.setRequires(requires);
    }
}
