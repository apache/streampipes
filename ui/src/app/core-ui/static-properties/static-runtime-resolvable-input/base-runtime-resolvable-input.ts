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

import { AbstractStaticPropertyRenderer } from '../base/abstract-static-property';
import {
    ExtensionDeploymentConfiguration,
    RuntimeOptionsRequest,
    RuntimeOptionsResponse,
    RuntimeResolvableAnyStaticProperty,
    RuntimeResolvableGroupStaticProperty,
    RuntimeResolvableOneOfStaticProperty,
    RuntimeResolvableTreeInputStaticProperty,
    SpLogMessage,
    StaticProperty,
    StaticPropertyUnion,
    TreeInputNode,
} from '@streampipes/platform-services';
import { RuntimeResolvableService } from './runtime-resolvable.service';
import { Observable } from 'rxjs';
import {
    Directive,
    Input,
    OnChanges,
    SimpleChanges,
    inject,
} from '@angular/core';

@Directive()
export abstract class BaseRuntimeResolvableInput<
    T extends
        | RuntimeResolvableAnyStaticProperty
        | RuntimeResolvableGroupStaticProperty
        | RuntimeResolvableOneOfStaticProperty
        | RuntimeResolvableTreeInputStaticProperty,
>
    extends AbstractStaticPropertyRenderer<T>
    implements OnChanges
{
    protected runtimeResolvableService = inject(RuntimeResolvableService);

    @Input() deploymentConfiguration: ExtensionDeploymentConfiguration;

    showOptions = false;
    loading = false;
    error = false;
    errorMessage: SpLogMessage;
    private lastDependencyRevisionKey: string;

    onInit() {}

    loadOptionsFromRestApi(node?: TreeInputNode) {
        const resolvableOptionsParameterRequest = new RuntimeOptionsRequest();
        resolvableOptionsParameterRequest.staticProperties =
            this.staticProperties;
        resolvableOptionsParameterRequest.requestId =
            this.staticProperty.internalName;

        if (this.pipelineElement) {
            resolvableOptionsParameterRequest.inputStreams =
                this.pipelineElement.inputStreams;
            resolvableOptionsParameterRequest.appId =
                this.pipelineElement.appId;
            resolvableOptionsParameterRequest.belongsTo =
                this.pipelineElement.belongsTo;
            resolvableOptionsParameterRequest.deploymentConfiguration =
                this.pipelineElement.deploymentConfiguration;
        } else {
            resolvableOptionsParameterRequest.deploymentConfiguration =
                this.deploymentConfiguration;
        }
        this.showOptions = false;
        this.loading = true;
        this.error = false;
        this.errorMessage = undefined;
        const observable: Observable<RuntimeOptionsResponse> = this.adapterId
            ? this.runtimeResolvableService.fetchRemoteOptionsForAdapter(
                  resolvableOptionsParameterRequest,
                  this.adapterId,
              )
            : this.runtimeResolvableService.fetchRemoteOptionsForPipelineElement(
                  resolvableOptionsParameterRequest,
              );
        observable.subscribe(
            msg => {
                const property = StaticProperty.fromDataUnion(
                    msg.staticProperty,
                );
                if (this.isRuntimeResolvableProperty(property)) {
                    this.afterOptionsLoaded(this.parse(property), node);
                }
                this.loading = false;
                this.showOptions = true;
            },
            errorMessage => {
                this.loading = false;
                this.showOptions = true;
                this.error = true;
                this.errorMessage = errorMessage.error as SpLogMessage;
                this.afterErrorReceived();
            },
        );
    }

    isRuntimeResolvableProperty(property: StaticPropertyUnion) {
        return (
            property instanceof RuntimeResolvableAnyStaticProperty ||
            property instanceof RuntimeResolvableOneOfStaticProperty ||
            property instanceof RuntimeResolvableTreeInputStaticProperty ||
            property instanceof RuntimeResolvableGroupStaticProperty
        );
    }

    ngOnChanges(changes: SimpleChanges): void {
        if (
            changes['completedConfigurations'] &&
            this.staticProperty.dependsOn?.length > 0
        ) {
            const dependencyRevisionKey = this.makeDependencyRevisionKey();
            if (
                dependencyRevisionKey !== this.lastDependencyRevisionKey &&
                this.staticPropertyUtils.allDependenciesSatisfied(
                    this.staticProperty.dependsOn,
                    this.completedConfigurations,
                )
            ) {
                this.lastDependencyRevisionKey = dependencyRevisionKey;
                this.loadOptionsFromRestApi();
            }
        }
    }

    private makeDependencyRevisionKey(): string {
        return this.staticProperty.dependsOn
            .map(dependency => {
                const completedConfig = this.completedConfigurations.find(
                    config => config.staticPropertyInternalName === dependency,
                );
                return `${dependency}:${completedConfig?.revision ?? 0}`;
            })
            .join('|');
    }

    abstract parse(staticProperty: StaticPropertyUnion): T;

    abstract afterOptionsLoaded(staticProperty: T, node?: TreeInputNode): void;

    abstract afterErrorReceived(): void;
}
