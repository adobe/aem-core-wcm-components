/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
 ~ Copyright 2020 Adobe
 ~
 ~ Licensed under the Apache License, Version 2.0 (the "License");
 ~ you may not use this file except in compliance with the License.
 ~ You may obtain a copy of the License at
 ~
 ~     http://www.apache.org/licenses/LICENSE-2.0
 ~
 ~ Unless required by applicable law or agreed to in writing, software
 ~ distributed under the License is distributed on an "AS IS" BASIS,
 ~ WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 ~ See the License for the specific language governing permissions and
 ~ limitations under the License.
 ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
package com.adobe.cq.wcm.core.components.internal.services;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.apache.sling.api.resource.Resource;
import org.apache.sling.caconfig.management.ConfigurationManager;
import org.apache.sling.caconfig.management.ConfigurationResourceResolverConfig;
import org.apache.sling.caconfig.management.multiplexer.ConfigurationResourceResolvingStrategyMultiplexer;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.ReferenceCardinality;
import org.osgi.service.component.annotations.ReferencePolicy;
import org.osgi.service.component.annotations.ReferencePolicyOption;
import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.Designate;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;

import com.day.cq.wcm.api.Page;
import com.day.cq.wcm.api.PageManager;
import com.day.cq.wcm.api.reference.Reference;
import com.day.cq.wcm.api.reference.ReferenceProvider;

import static com.adobe.cq.wcm.core.components.util.ComponentUtils.NN_SLING_CONFIGS;

/**
 * Provides Context Aware Configuration references for a given resource.
 */
@Designate(ocd = CaConfigReferenceProvider.Config.class)
@Component(
        service = ReferenceProvider.class
)
public class CaConfigReferenceProvider implements ReferenceProvider {
    @ObjectClassDefinition(
            name = "Core Components Context-Aware Configuration Reference Provider"
    )
    @interface Config {
        @AttributeDefinition(
                name = "Enabled",
                description = "Enable this reference provider"
        )
        boolean enabled() default true;
    }
    private static final String CA_CONFIG_REFERENCE_TYPE = "caconfig";

    /**
     * The {@link ConfigurationManager} service;
     */
    @org.osgi.service.component.annotations.Reference
    private ConfigurationManager configurationManager;

    /**
     * The {@link ConfigurationResourceResolvingStrategyMultiplexer} service, used to look up a configuration resource
     * in all configured bucket names at once.
     */
    @org.osgi.service.component.annotations.Reference
    private ConfigurationResourceResolvingStrategyMultiplexer configurationResourceResolvingStrategy;

    /**
     * The {@link ConfigurationResourceResolverConfig} service, which provides the configured bucket names
     * ({@code sling:configs} plus any additional ones). Where it is not registered, only {@code sling:configs}
     * is used.
     */
    @org.osgi.service.component.annotations.Reference(
            cardinality = ReferenceCardinality.OPTIONAL,
            policy = ReferencePolicy.DYNAMIC,
            policyOption = ReferencePolicyOption.GREEDY
    )
    private volatile ConfigurationResourceResolverConfig configurationResourceResolverConfig;

    private boolean enabled;

    @Activate
    protected void activate(Config config) {
        enabled = config.enabled();
    }

    @Deactivate
    protected void deactivate() {
        enabled = false;
    }

    @Override
    public List<Reference> findReferences(Resource resource) {
        if (!enabled) {
            return Collections.emptyList();
        }

        List<Reference> references = new ArrayList<>();
        // If the resource is not part of a page: stop the processing
        PageManager pageManager = resource.getResourceResolver().adaptTo(PageManager.class);
        if (pageManager == null) {
            return references;
        }
        Page page = pageManager.getContainingPage(resource);
        if (page == null) {
            return references;
        }
        Collection<String> bucketNames = getConfigBucketNames();
        for (String config : configurationManager.getConfigurationNames()) {
            addCaConfigReference(config, bucketNames, resource, references);
        }
        return references;
    }

    private Collection<String> getConfigBucketNames() {
        ConfigurationResourceResolverConfig resolverConfig = configurationResourceResolverConfig;
        if (resolverConfig != null) {
            Collection<String> bucketNames = resolverConfig.configBucketNames();
            if (bucketNames != null && !bucketNames.isEmpty()) {
                return bucketNames;
            }
        }
        return Collections.singletonList(NN_SLING_CONFIGS);
    }

    private void addCaConfigReference(String configName, Collection<String> bucketNames, Resource resource, List<Reference> references) {
        Resource configResource = configurationResourceResolvingStrategy.getResource(resource, bucketNames, configName);
        if (configResource != null) {
            references.add(new Reference(CA_CONFIG_REFERENCE_TYPE, configName, configResource, getLastModificationTime(configResource)));
        }
    }

    private long getLastModificationTime(Resource configResource) {
        Page configPage = configResource.adaptTo(Page.class);
        if (configPage != null) {
            Calendar lastModified = configPage.getLastModified();
            return lastModified != null ? lastModified.getTimeInMillis() : -1L;
        } else {
            return configResource.getResourceMetadata().getModificationTime();
        }
    }
}
