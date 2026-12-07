/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

import { inject, Injectable } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import {
    TopologyLayer,
    TopologyNode,
    TopologyNodeStatus,
    TopologyNodeType,
} from '@streampipes/platform-services';
import { SpStatusTone } from '@streampipes/shared-ui';
import { TopologyTypes } from './topology-types';

const ELEMENT_ID_PLACEHOLDER = '{elementId}';

/** Node attribute with the context of a node; see TopologyNode.CONTEXT. */
export const CONTEXT_ATTRIBUTE = 'context';

/** Router commands and query parameters of a node's detail page. */
export interface TopologyDetailLink {
    commands: string[];
    queryParams: Record<string, string>;
}

/**
 * Translatable texts and routes for topology node types, statuses and
 * endpoint attributes. Contributed node types fall back to the label the
 * backend sends.
 */
@Injectable({ providedIn: 'root' })
export class TopologyLabelsService {
    private translate = inject(TranslateService);

    /** The types of one loaded graph; build it once per graph. */
    forTypes(nodeTypes: TopologyNodeType[]): TopologyTypes {
        return new TopologyTypes(nodeTypes ?? [], this);
    }

    typeLabel(typeId: string, type?: TopologyNodeType): string {
        switch (typeId) {
            case 'inbound-endpoint':
                return this.translate.instant('Endpoint');
            case 'outbound-endpoint':
                return this.translate.instant('Outbound endpoint');
            case 'adapter':
                return this.translate.instant('Adapter');
            case 'pipeline':
                return this.translate.instant('Pipeline');
            case 'dataset':
                return this.translate.instant('Dataset');
            case 'chart':
                return this.translate.instant('Chart');
            case 'dashboard':
                return this.translate.instant('Dashboard');
            default:
                // Contributed types bring an English label; projects that
                // contribute them add it to their translation files.
                return type?.label
                    ? this.translate.instant(type.label)
                    : typeId;
        }
    }

    /**
     * Short label for a node card. Endpoint URIs drop their scheme, since the
     * protocol is shown below the label; the full URI stays in the details.
     */
    nodeLabel(node: TopologyNode): string {
        return this.isEndpoint(node.type)
            ? (node.label ?? '').replace(/^[a-z][a-z0-9+.-]*:\/\//i, '')
            : (node.label ?? '');
    }

    /**
     * Second line of a node card: the type, prefixed by the protocol for
     * endpoints and followed by the context of the node, if it has one.
     */
    nodeSubtitle(node: TopologyNode, type?: TopologyNodeType): string {
        const typeLabel = this.typeLabel(node.type, type);
        const protocol = node.attributes?.['protocol'];
        if (this.isEndpoint(node.type) && protocol) {
            return `${protocol} · ${typeLabel}`;
        }
        const context = this.context(node);
        return context ? `${typeLabel} · ${context}` : typeLabel;
    }

    /**
     * What the resource belongs to, e.g. the line of a station's Insights
     * log; shown after the type, so that the label can name only what
     * distinguishes the node from its neighbours.
     */
    context(node: TopologyNode): string | undefined {
        return node.attributes?.[CONTEXT_ATTRIBUTE] || undefined;
    }

    /**
     * Language of resource names for hyphenation. Names are usually written
     * in the language the plant works in, which is the UI language more often
     * than the document language.
     */
    nameLanguage(): string {
        return this.translate.getCurrentLang() || 'en';
    }

    /**
     * Splits a technical name after the separators _ . / : so that a
     * template can put a line break opportunity (<wbr>) after each part.
     */
    breakParts(text: string | undefined): string[] {
        return (text ?? '').split(/(?<=[_./:])/);
    }

    isEndpoint(typeId: string): boolean {
        return typeId === 'inbound-endpoint' || typeId === 'outbound-endpoint';
    }

    /**
     * Column title of a layer. Titles name the role of the layer rather than
     * a core resource type, because extending projects add their own types
     * to the layers (e.g. AI pipelines to processing, Insights logs to
     * analysis).
     */
    layerLabel(layer: TopologyLayer): string {
        switch (layer) {
            case 'SOURCE':
                return this.translate.instant('Sources');
            case 'INGEST':
                return this.translate.instant('Ingestion');
            case 'PROCESS':
                return this.translate.instant('Processing');
            case 'STORE':
                return this.translate.instant('Storage');
            case 'CONSUME':
                return this.translate.instant('Analysis');
            case 'PRESENT':
                return this.translate.instant('Presentation');
        }
    }

    /**
     * Domain colour of a node type; external endpoints use the neutral role.
     */
    typeColor(typeId: string): string {
        switch (typeId) {
            case 'adapter':
                return 'var(--color-adapter)';
            case 'pipeline':
                return 'var(--color-pipeline)';
            case 'dataset':
                return 'var(--color-measurement)';
            case 'chart':
                return 'var(--color-data-view)';
            case 'dashboard':
                return 'var(--color-dashboard)';
            default:
                return 'var(--color-neutral)';
        }
    }

    statusTone(status: TopologyNodeStatus): SpStatusTone | undefined {
        switch (status) {
            case 'RUNNING':
                return 'success';
            case 'STOPPED':
                return 'neutral';
            case 'WARNING':
                return 'warning';
            case 'ERROR':
                return 'error';
            default:
                return undefined;
        }
    }

    statusLabel(status: TopologyNodeStatus): string | undefined {
        switch (status) {
            case 'RUNNING':
                return this.translate.instant('Running');
            case 'STOPPED':
                return this.translate.instant('Stopped');
            case 'WARNING':
                return this.translate.instant('Needs attention');
            case 'ERROR':
                return this.translate.instant('Error');
            default:
                return undefined;
        }
    }

    attributeLabel(key: string, fallback: string): string {
        switch (key) {
            case 'protocol':
                return this.translate.instant('Protocol');
            case 'widgetType':
                return this.translate.instant('Chart type');
            case 'appId':
                return this.translate.instant('Connector');
            case 'topic':
                return this.translate.instant('Topic');
            case 'authentication':
                return this.translate.instant('Authentication');
            case 'tls':
                return this.translate.instant('TLS');
            default:
                return fallback ?? key;
        }
    }

    attributeValue(key: string, value: string): string {
        if (key === 'tls') {
            return value === 'true'
                ? this.translate.instant('Yes')
                : this.translate.instant('No');
        }
        switch (value) {
            case 'ANONYMOUS':
                return this.translate.instant('Anonymous');
            case 'USERNAME_PASSWORD':
                return this.translate.instant('Username and password');
            case 'CERTIFICATE':
                return this.translate.instant('Certificate');
            case 'TOKEN':
                return this.translate.instant('Token');
            case 'PULL':
                return this.translate.instant('Pull');
            case 'SUBSCRIPTION':
                return this.translate.instant('Subscription');
            default:
                return value;
        }
    }

    /**
     * Link to the detail page of the resource, built from the route template
     * of its node type, e.g. "/insights/{elementId}/plant-view?tab=state";
     * undefined if the type has none.
     */
    detailRoute(
        node: TopologyNode,
        type?: TopologyNodeType,
    ): TopologyDetailLink | undefined {
        if (!node.elementId || !type?.detailRoute) {
            return undefined;
        }
        const [path, query] = type.detailRoute.split('?', 2);
        const segments = path
            .split('/')
            .filter(segment => segment.length > 0)
            .map(segment =>
                segment === ELEMENT_ID_PLACEHOLDER ? node.elementId : segment,
            );
        if (segments.length === 0) {
            return undefined;
        }
        const queryParams: Record<string, string> = {};
        new URLSearchParams(query ?? '').forEach((value, key) => {
            queryParams[key] =
                value === ELEMENT_ID_PLACEHOLDER ? node.elementId : value;
        });
        return {
            commands: ['/' + segments[0], ...segments.slice(1)],
            queryParams,
        };
    }
}
