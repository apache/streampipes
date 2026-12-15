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

import { TopologyNode, TopologyNodeType } from '@streampipes/platform-services';
import type {
    TopologyDetailLink,
    TopologyLabelsService,
} from './topology-labels.service';

const FALLBACK_ICON = 'circle';

/** Number of nodes of one type, with what a summary shows for the type. */
export interface TopologyTypeCount {
    typeId: string;
    label: string;
    icon: string;
    count: number;
}

/**
 * The node types of one loaded graph and everything the views derive from
 * them: icon, translated label, card subtitle, detail link and counts. Built
 * once per graph (TopologyLabelsService.forTypes), so every view shows a type
 * the same way.
 */
export class TopologyTypes {
    private readonly byId: Map<string, TopologyNodeType>;

    constructor(
        readonly all: TopologyNodeType[],
        private readonly labels: TopologyLabelsService,
    ) {
        this.byId = new Map(all.map(type => [type.id, type]));
    }

    get(typeId: string): TopologyNodeType | undefined {
        return this.byId.get(typeId);
    }

    icon(node: TopologyNode): string {
        return this.byId.get(node.type)?.icon ?? FALLBACK_ICON;
    }

    label(node: TopologyNode): string {
        return this.labels.typeLabel(node.type, this.byId.get(node.type));
    }

    subtitle(node: TopologyNode): string {
        return this.labels.nodeSubtitle(node, this.byId.get(node.type));
    }

    route(node: TopologyNode): TopologyDetailLink | undefined {
        return this.labels.detailRoute(node, this.byId.get(node.type));
    }

    color(node: TopologyNode): string {
        return this.labels.typeColor(node.type);
    }

    /**
     * Nodes per type, in the order of the types.
     *
     * @param includeEmpty also list types without nodes
     */
    counts(nodes: TopologyNode[], includeEmpty = false): TopologyTypeCount[] {
        const counts = new Map<string, number>();
        nodes.forEach(node =>
            counts.set(node.type, (counts.get(node.type) ?? 0) + 1),
        );
        return this.all
            .filter(type => includeEmpty || counts.has(type.id))
            .map(type => ({
                typeId: type.id,
                label: this.labels.typeLabel(type.id, type),
                icon: type.icon ?? FALLBACK_ICON,
                count: counts.get(type.id) ?? 0,
            }));
    }
}
