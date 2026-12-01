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

/**
 * Translatable texts and routes for topology node types, statuses and
 * endpoint attributes. Contributed node types fall back to the label the
 * backend sends.
 */
@Injectable({ providedIn: 'root' })
export class TopologyLabelsService {
    private translate = inject(TranslateService);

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
                return type?.label ?? typeId;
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
     * endpoints.
     */
    nodeSubtitle(node: TopologyNode, type?: TopologyNodeType): string {
        const typeLabel = this.typeLabel(node.type, type);
        const protocol = node.attributes?.['protocol'];
        return this.isEndpoint(node.type) && protocol
            ? `${protocol} · ${typeLabel}`
            : typeLabel;
    }

    isEndpoint(typeId: string): boolean {
        return typeId === 'inbound-endpoint' || typeId === 'outbound-endpoint';
    }

    layerLabel(layer: TopologyLayer): string {
        switch (layer) {
            case 'SOURCE':
                return this.translate.instant('Sources');
            case 'INGEST':
                return this.translate.instant('Adapters');
            case 'PROCESS':
                return this.translate.instant('Pipelines');
            case 'STORE':
                return this.translate.instant('Datasets and targets');
            case 'CONSUME':
                return this.translate.instant('Charts');
            case 'PRESENT':
                return this.translate.instant('Dashboards');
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
            case 'PULL':
                return this.translate.instant('Pull');
            case 'SUBSCRIPTION':
                return this.translate.instant('Subscription');
            default:
                return value;
        }
    }

    /**
     * Route to the detail page of the resource, if the UI has one.
     */
    detailRoute(node: TopologyNode): string[] | undefined {
        if (!node.elementId) {
            return undefined;
        }
        switch (node.type) {
            case 'adapter':
                return ['/connect', 'details', node.elementId];
            case 'pipeline':
                return ['/pipelines', 'details', node.elementId];
            case 'dataset':
                return ['/datasets', node.elementId];
            case 'chart':
                return ['/chart', node.elementId];
            case 'dashboard':
                return ['/dashboard', node.elementId];
            default:
                return undefined;
        }
    }
}
