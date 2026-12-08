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
import { Router } from '@angular/router';
import { TopologyNode } from '@streampipes/platform-services';
import { TopologyTypes } from './topology-types';

/**
 * Navigation shared by the topology tabs: to a node in the graph, or to the
 * detail page of the resource behind it.
 */
@Injectable({ providedIn: 'root' })
export class TopologyNavigationService {
    private router = inject(Router);

    showInGraph(nodeId: string): void {
        void this.router.navigate(['topology', 'graph'], {
            queryParams: { node: nodeId },
        });
    }

    /** Opens the detail page of the node's resource, if its type has one. */
    open(node: TopologyNode, types: TopologyTypes): void {
        const route = types.route(node);
        if (route) {
            void this.router.navigate(route.commands, {
                queryParams: route.queryParams,
            });
        }
    }
}
