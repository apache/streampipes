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
    TopologyFinding,
    TopologyFindingRuleDescription,
    TopologyFindingSeverity,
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

    /**
     * Name of a finding rule. Contributed rules fall back to the label the
     * backend sends.
     */
    ruleLabel(ruleId: string, rule?: TopologyFindingRuleDescription): string {
        switch (ruleId) {
            case 'broken-chain':
                return this.translate.instant('Broken chain');
            case 'stale-dataset':
                return this.translate.instant('Stale dataset');
            case 'chart-on-missing-data':
                return this.translate.instant('Chart on missing data');
            case 'shared-endpoint':
                return this.translate.instant('Shared endpoint');
            case 'unused-adapter':
                return this.translate.instant('Unused adapter');
            case 'orphaned-dataset':
                return this.translate.instant('Orphaned dataset');
            default:
                return rule?.label
                    ? this.translate.instant(rule.label)
                    : ruleId;
        }
    }

    /**
     * What a rule checks. Contributed rules fall back to the description the
     * backend sends.
     */
    ruleDescription(
        ruleId: string,
        rule?: TopologyFindingRuleDescription,
    ): string {
        switch (ruleId) {
            case 'broken-chain':
                return this.translate.instant(
                    'A running resource whose source is stopped, e.g. a pipeline whose adapter is stopped.',
                );
            case 'stale-dataset':
                return this.translate.instant(
                    'A dataset that is read but no longer written, because its pipelines are stopped or were deleted.',
                );
            case 'chart-on-missing-data':
                return this.translate.instant(
                    'A chart whose dataset no longer exists or whose dataset schema changed.',
                );
            case 'shared-endpoint':
                return this.translate.instant(
                    'Several adapters read the same topic or connect to the same device; one adapter could provide the data for all of them.',
                );
            case 'unused-adapter':
                return this.translate.instant(
                    'A running adapter whose data no pipeline reads. Functions are not part of the topology.',
                );
            case 'orphaned-dataset':
                return this.translate.instant(
                    'A dataset that nothing writes or reads.',
                );
            default:
                return rule?.description ?? '';
        }
    }

    /**
     * What a finding means for its resource, without naming it, since the
     * resource is shown next to it. Every rule and reason the core knows has
     * its own text; anything else, e.g. a contributed rule or a reason added
     * later, falls back to the message the backend sends.
     */
    findingText(finding: TopologyFinding): string {
        switch (`${finding.rule}/${finding.reason ?? ''}`) {
            case 'broken-chain/all-sources-stopped':
                return this.translate.instant(
                    'Runs, but its source is stopped.',
                );
            case 'broken-chain/some-sources-stopped':
                return this.translate.instant(
                    'Runs, but one of its sources is stopped.',
                );
            case 'stale-dataset/writers-stopped':
                return this.translate.instant(
                    'Is read, but every pipeline that writes it is stopped.',
                );
            case 'stale-dataset/no-writer':
                return this.translate.instant(
                    'Is read, but nothing writes it, e.g. imported data or data of a deleted pipeline.',
                );
            case 'chart-on-missing-data/no-dataset':
                return this.translate.instant('Its dataset no longer exists.');
            case 'chart-on-missing-data/schema-changed':
                return this.translate.instant(
                    'Needs attention after the schema of its dataset changed.',
                );
            case 'shared-endpoint/same-topic':
                return this.translate.instant(
                    'Several adapters read the same topic.',
                );
            case 'shared-endpoint/same-device':
                return this.translate.instant(
                    'Several adapters connect to this endpoint.',
                );
            case 'unused-adapter/':
                return this.translate.instant(
                    'Runs, but nothing reads its data.',
                );
            case 'orphaned-dataset/':
                return this.translate.instant('Nothing writes or reads it.');
            default:
                return finding.message ?? '';
        }
    }

    /** Heading of the nodes a finding relates to, e.g. the stopped source. */
    relatedLabel(finding: TopologyFinding): string {
        switch (finding.rule) {
            case 'broken-chain':
                return this.translate.instant('Stopped source');
            case 'stale-dataset':
                return this.translate.instant('Written by');
            case 'chart-on-missing-data':
                return this.translate.instant('Shown in');
            case 'shared-endpoint':
                return this.translate.instant('Read by');
            default:
                return this.translate.instant('Related');
        }
    }

    severityLabel(severity: TopologyFindingSeverity): string {
        switch (severity) {
            case 'ERROR':
                return this.translate.instant('Error');
            case 'WARNING':
                return this.translate.instant('Warning');
            default:
                return this.translate.instant('Hint');
        }
    }

    severityTone(severity: TopologyFindingSeverity): SpStatusTone {
        switch (severity) {
            case 'ERROR':
                return 'error';
            case 'WARNING':
                return 'warning';
            default:
                return 'neutral';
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
            case 'subject':
                return this.translate.instant('Subject');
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
