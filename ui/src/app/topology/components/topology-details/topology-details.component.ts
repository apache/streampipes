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

import {
    Component,
    computed,
    inject,
    input,
    model,
    output,
    signal,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MatButton, MatIconButton } from '@angular/material/button';
import {
    MatButtonToggle,
    MatButtonToggleGroup,
} from '@angular/material/button-toggle';
import { MatFormField } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe } from '@ngx-translate/core';
import {
    EndpointAttribute,
    PipelineElementAssetService,
    TopologyGraph,
    TopologyDirection,
    TopologyNode,
} from '@streampipes/platform-services';
import {
    FeatureCardService,
    SpStatusLabelComponent,
} from '@streampipes/shared-ui';
import {
    CONTEXT_ATTRIBUTE,
    TopologyDetailLink,
    TopologyLabelsService,
} from '../../services/topology-labels.service';

interface Neighbour {
    node: TopologyNode;
    attributes: EndpointAttribute[];
}

interface TypeCount {
    typeId: string;
    label: string;
    icon: string;
    count: number;
}

@Component({
    selector: 'sp-topology-details',
    templateUrl: './topology-details.component.html',
    styleUrls: ['./topology-details.component.scss'],
    imports: [
        NgTemplateOutlet,
        RouterLink,
        MatButton,
        MatIconButton,
        MatButtonToggleGroup,
        MatButtonToggle,
        MatFormField,
        MatSelect,
        MatOption,
        MatIcon,
        MatTooltip,
        SpStatusLabelComponent,
        TranslatePipe,
    ],
})
export class TopologyDetailsComponent {
    readonly graph = input.required<TopologyGraph>();
    readonly nodeId = input<string | null>(null);
    readonly direction = model<TopologyDirection>('both');
    readonly depth = model(0);

    readonly nodeSelected = output<string>();
    readonly impactRequested = output<void>();
    readonly closed = output<void>();

    protected readonly depthOptions = [1, 2, 3];

    protected labels = inject(TopologyLabelsService);
    private featureCardService = inject(FeatureCardService);
    private assetService = inject(PipelineElementAssetService);

    /** Connectors whose icon could not be loaded; they show the app id instead. */
    private readonly missingIcons = signal(new Set<string>());

    private readonly nodesById = computed(
        () => new Map(this.graph().nodes.map(node => [node.id, node])),
    );

    private readonly typesById = computed(
        () => new Map(this.graph().nodeTypes.map(type => [type.id, type])),
    );

    protected readonly node = computed(() =>
        this.nodeId() ? this.nodesById().get(this.nodeId()) : undefined,
    );

    protected readonly upstream = computed<Neighbour[]>(() =>
        this.graph()
            .edges.filter(edge => edge.target === this.nodeId())
            .map(edge => ({
                node: this.nodesById().get(edge.source),
                attributes: edge.attributes ?? [],
            }))
            .filter(neighbour => neighbour.node !== undefined),
    );

    protected readonly downstream = computed<Neighbour[]>(() =>
        this.graph()
            .edges.filter(edge => edge.source === this.nodeId())
            .map(edge => ({
                node: this.nodesById().get(edge.target),
                attributes: edge.attributes ?? [],
            }))
            .filter(neighbour => neighbour.node !== undefined),
    );

    protected readonly typeCounts = computed<TypeCount[]>(() =>
        this.graph().nodeTypes.map(type => ({
            typeId: type.id,
            label: this.labels.typeLabel(type.id, type),
            icon: type.icon,
            count: this.graph().nodes.filter(node => node.type === type.id)
                .length,
        })),
    );

    /** The label split after _ . / : so the template can offer line breaks there. */
    protected readonly nameParts = computed(() =>
        this.labels.breakParts(this.node()?.label),
    );

    protected readonly attributes = computed(() =>
        Object.entries(this.node()?.attributes ?? {}).filter(
            ([key]) => key !== CONTEXT_ATTRIBUTE,
        ),
    );

    protected detailRoute(node: TopologyNode): TopologyDetailLink | undefined {
        return this.labels.detailRoute(node, this.typesById().get(node.type));
    }

    protected typeLabel(node: TopologyNode): string {
        return this.labels.typeLabel(
            node.type,
            this.typesById().get(node.type),
        );
    }

    protected typeIcon(node: TopologyNode): string {
        return this.typesById().get(node.type)?.icon ?? 'circle';
    }

    /** Feature cards are registered per resource type with the same ids. */
    protected hasPreview(node: TopologyNode): boolean {
        return (
            !!node.elementId &&
            this.featureCardService.supportsFeatureCard(node.type)
        );
    }

    protected openPreview(node: TopologyNode): void {
        this.featureCardService.openFeatureCard(node.type, node.elementId);
    }

    protected showsConnectorIcon(key: string, appId: string): boolean {
        return key === 'appId' && !this.missingIcons().has(appId);
    }

    protected connectorIconUrl(appId: string): string {
        return this.assetService.getAssetUrl(appId) + '/icon';
    }

    protected iconFailed(appId: string): void {
        this.missingIcons.update(ids => new Set(ids).add(appId));
    }
}
