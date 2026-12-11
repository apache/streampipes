/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
// @ts-nocheck
// Generated using typescript-generator version 3.2.1263 on 2026-12-09 18:08:13.

export class NamedStreamPipesEntity implements Storable {
    '@class':
        | 'org.apache.streampipes.model.SpDataStream'
        | 'org.apache.streampipes.model.base.VersionedNamedStreamPipesEntity'
        | 'org.apache.streampipes.model.connect.adapter.AdapterDescription'
        | 'org.apache.streampipes.model.base.InvocableStreamPipesEntity'
        | 'org.apache.streampipes.model.graph.DataSinkInvocation'
        | 'org.apache.streampipes.model.graph.DataProcessorInvocation';
    'appId': string;
    'connectedTo': string[];
    'description': string;
    'dom': string;
    'elementId': string;
    'includedAssets': string[];
    'includedLocales': string[];
    'includesAssets': boolean;
    'includesLocales': boolean;
    'internallyManaged': boolean;
    'name': string;
    'rev': string;

    static 'fromData'(
        data: NamedStreamPipesEntity,
        target?: NamedStreamPipesEntity,
    ): NamedStreamPipesEntity {
        if (!data) {
            return data;
        }
        const instance = target || new NamedStreamPipesEntity();
        instance['@class'] = data['@class'];
        instance.appId = data.appId;
        instance.connectedTo = __getCopyArrayFn(__identity<string>())(
            data.connectedTo,
        );
        instance.description = data.description;
        instance.dom = data.dom;
        instance.elementId = data.elementId;
        instance.includedAssets = __getCopyArrayFn(__identity<string>())(
            data.includedAssets,
        );
        instance.includedLocales = __getCopyArrayFn(__identity<string>())(
            data.includedLocales,
        );
        instance.includesAssets = data.includesAssets;
        instance.includesLocales = data.includesLocales;
        instance.internallyManaged = data.internallyManaged;
        instance.name = data.name;
        instance.rev = data.rev;
        return instance;
    }
}

export class VersionedNamedStreamPipesEntity extends NamedStreamPipesEntity {
    '@class':
        | 'org.apache.streampipes.model.base.VersionedNamedStreamPipesEntity'
        | 'org.apache.streampipes.model.connect.adapter.AdapterDescription'
        | 'org.apache.streampipes.model.base.InvocableStreamPipesEntity'
        | 'org.apache.streampipes.model.graph.DataSinkInvocation'
        | 'org.apache.streampipes.model.graph.DataProcessorInvocation';
    'version': number;

    static 'fromData'(
        data: VersionedNamedStreamPipesEntity,
        target?: VersionedNamedStreamPipesEntity,
    ): VersionedNamedStreamPipesEntity {
        if (!data) {
            return data;
        }
        const instance = target || new VersionedNamedStreamPipesEntity();
        super.fromData(data, instance);
        instance.version = data.version;
        return instance;
    }
}

export class AdapterDescription
    extends VersionedNamedStreamPipesEntity
    implements PersistPipelineOwner
{
    '@class': 'org.apache.streampipes.model.connect.adapter.AdapterDescription';
    'config': StaticPropertyUnion[];
    'correspondingDataStreamElementId': string;
    /**
     * @deprecated
     */
    'correspondingServiceGroup': string;
    'createdAt': number;
    'dataStream': SpDataStream;
    'deploymentConfiguration': ExtensionDeploymentConfiguration;
    'eventGrounding': EventGrounding;
    'eventSchema': EventSchema;
    'icon': string;
    'persistPipelineHealth': PipelineHealthStatus;
    'persistPipelineIds': string[];
    'persistPipelines': Pipeline[];
    'rules': TransformationRuleDescriptionUnion[];
    'running': boolean;
    'selectedEndpointUrl': string;
    'selectedServiceId': string;
    'transformationConfig': TransformationConfig;

    static 'fromData'(
        data: AdapterDescription,
        target?: AdapterDescription,
    ): AdapterDescription {
        if (!data) {
            return data;
        }
        const instance = target || new AdapterDescription();
        super.fromData(data, instance);
        instance.config = __getCopyArrayFn(StaticProperty.fromDataUnion)(
            data.config,
        );
        instance.correspondingDataStreamElementId =
            data.correspondingDataStreamElementId;
        instance.correspondingServiceGroup = data.correspondingServiceGroup;
        instance.createdAt = data.createdAt;
        instance.dataStream = SpDataStream.fromData(data.dataStream);
        instance.deploymentConfiguration =
            ExtensionDeploymentConfiguration.fromData(
                data.deploymentConfiguration,
            );
        instance.eventGrounding = EventGrounding.fromData(data.eventGrounding);
        instance.eventSchema = EventSchema.fromData(data.eventSchema);
        instance.icon = data.icon;
        instance.persistPipelineHealth = data.persistPipelineHealth;
        instance.persistPipelineIds = __getCopyArrayFn(__identity<string>())(
            data.persistPipelineIds,
        );
        instance.persistPipelines = __getCopyArrayFn(Pipeline.fromData)(
            data.persistPipelines,
        );
        instance.rules = __getCopyArrayFn(
            TransformationRuleDescription.fromDataUnion,
        )(data.rules);
        instance.running = data.running;
        instance.selectedEndpointUrl = data.selectedEndpointUrl;
        instance.selectedServiceId = data.selectedServiceId;
        instance.transformationConfig = TransformationConfig.fromData(
            data.transformationConfig,
        );
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class TransformationRuleDescription {
    '@class':
        | 'org.apache.streampipes.model.connect.rules.value.ValueTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.AddTimestampRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.AddValueTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.TimestampTranfsformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.UnitTransformRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.RegexTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.ChangeDatatypeTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.CorrectionValueTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.stream.StreamTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.stream.EventRateTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.stream.RemoveDuplicatesTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.SchemaTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.DeleteRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.RenameRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.MoveRuleDescription';
    'rulePriority': number;

    static 'fromData'(
        data: TransformationRuleDescription,
        target?: TransformationRuleDescription,
    ): TransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new TransformationRuleDescription();
        instance['@class'] = data['@class'];
        instance.rulePriority = data.rulePriority;
        return instance;
    }

    static 'fromDataUnion'(
        data: TransformationRuleDescriptionUnion,
    ): TransformationRuleDescriptionUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.connect.rules.value.AddTimestampRuleDescription':
                return AddTimestampRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.AddValueTransformationRuleDescription':
                return AddValueTransformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.TimestampTranfsformationRuleDescription':
                return TimestampTranfsformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.UnitTransformRuleDescription':
                return UnitTransformRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.stream.EventRateTransformationRuleDescription':
                return EventRateTransformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.stream.RemoveDuplicatesTransformationRuleDescription':
                return RemoveDuplicatesTransformationRuleDescription.fromData(
                    data,
                );
            case 'org.apache.streampipes.model.connect.rules.schema.DeleteRuleDescription':
                return DeleteRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.schema.RenameRuleDescription':
                return RenameRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.RegexTransformationRuleDescription':
                return RegexTransformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.schema.MoveRuleDescription':
                return MoveRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.ChangeDatatypeTransformationRuleDescription':
                return ChangeDatatypeTransformationRuleDescription.fromData(
                    data,
                );
            case 'org.apache.streampipes.model.connect.rules.value.CorrectionValueTransformationRuleDescription':
                return CorrectionValueTransformationRuleDescription.fromData(
                    data,
                );
        }
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class ValueTransformationRuleDescription extends TransformationRuleDescription {
    '@class':
        | 'org.apache.streampipes.model.connect.rules.value.ValueTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.AddTimestampRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.AddValueTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.TimestampTranfsformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.UnitTransformRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.RegexTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.ChangeDatatypeTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.value.CorrectionValueTransformationRuleDescription';

    static 'fromData'(
        data: ValueTransformationRuleDescription,
        target?: ValueTransformationRuleDescription,
    ): ValueTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new ValueTransformationRuleDescription();
        super.fromData(data, instance);
        return instance;
    }

    static 'fromDataUnion'(
        data: ValueTransformationRuleDescriptionUnion,
    ): ValueTransformationRuleDescriptionUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.connect.rules.value.AddTimestampRuleDescription':
                return AddTimestampRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.AddValueTransformationRuleDescription':
                return AddValueTransformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.TimestampTranfsformationRuleDescription':
                return TimestampTranfsformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.UnitTransformRuleDescription':
                return UnitTransformRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.value.CorrectionValueTransformationRuleDescription':
                return CorrectionValueTransformationRuleDescription.fromData(
                    data,
                );
            case 'org.apache.streampipes.model.connect.rules.value.RegexTransformationRuleDescription':
                return RegexTransformationRuleDescription.fromData(data);
        }
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class AddTimestampRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.AddTimestampRuleDescription';
    'propertyScope': PropertyScope;
    'runtimeKey': string;

    static 'fromData'(
        data: AddTimestampRuleDescription,
        target?: AddTimestampRuleDescription,
    ): AddTimestampRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new AddTimestampRuleDescription();
        super.fromData(data, instance);
        instance.propertyScope = data.propertyScope;
        instance.runtimeKey = data.runtimeKey;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class AddValueTransformationRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.AddValueTransformationRuleDescription';
    'datatype': string;
    'description': string;
    'label': string;
    'measurementUnit': string;
    'propertyScope': PropertyScope;
    'runtimeKey': string;
    'semanticType': string;
    'staticValue': string;

    static 'fromData'(
        data: AddValueTransformationRuleDescription,
        target?: AddValueTransformationRuleDescription,
    ): AddValueTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new AddValueTransformationRuleDescription();
        super.fromData(data, instance);
        instance.datatype = data.datatype;
        instance.description = data.description;
        instance.label = data.label;
        instance.measurementUnit = data.measurementUnit;
        instance.propertyScope = data.propertyScope;
        instance.runtimeKey = data.runtimeKey;
        instance.semanticType = data.semanticType;
        instance.staticValue = data.staticValue;
        return instance;
    }
}

export class StaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.CodeInputStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.CollectionStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.ColorPickerStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.FileStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.FreeTextStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.MatchingStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableTreeInputStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.SecretStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternative'
        | 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives'
        | 'org.apache.streampipes.model.staticproperty.StaticPropertyGroup'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableGroupStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.SelectionStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.AnyStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.OneOfStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.MappingProperty'
        | 'org.apache.streampipes.model.staticproperty.MappingPropertyUnary'
        | 'org.apache.streampipes.model.staticproperty.MappingPropertyNary';
    'description': string;
    'internalName': string;
    'label': string;
    'optional': boolean;
    'staticPropertyType': StaticPropertyType;

    static 'fromData'(
        data: StaticProperty,
        target?: StaticProperty,
    ): StaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new StaticProperty();
        instance['@class'] = data['@class'];
        instance.description = data.description;
        instance.internalName = data.internalName;
        instance.label = data.label;
        instance.optional = data.optional;
        instance.staticPropertyType = data.staticPropertyType;
        return instance;
    }

    static 'fromDataUnion'(data: StaticPropertyUnion): StaticPropertyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.staticproperty.AnyStaticProperty':
                return AnyStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.CodeInputStaticProperty':
                return CodeInputStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.CollectionStaticProperty':
                return CollectionStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.ColorPickerStaticProperty':
                return ColorPickerStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.FileStaticProperty':
                return FileStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.FreeTextStaticProperty':
                return FreeTextStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.MappingPropertyUnary':
                return MappingPropertyUnary.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.MappingPropertyNary':
                return MappingPropertyNary.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.MatchingStaticProperty':
                return MatchingStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.OneOfStaticProperty':
                return OneOfStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty':
                return RuntimeResolvableAnyStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty':
                return RuntimeResolvableOneOfStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.RuntimeResolvableTreeInputStaticProperty':
                return RuntimeResolvableTreeInputStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.SecretStaticProperty':
                return SecretStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternative':
                return StaticPropertyAlternative.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives':
                return StaticPropertyAlternatives.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.StaticPropertyGroup':
                return StaticPropertyGroup.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty':
                return SlideToggleStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.RuntimeResolvableGroupStaticProperty':
                return RuntimeResolvableGroupStaticProperty.fromData(data);
        }
    }
}

export class SelectionStaticProperty extends StaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.SelectionStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.AnyStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.OneOfStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty';
    'horizontalRendering': boolean;
    'options': Option[];

    static 'fromData'(
        data: SelectionStaticProperty,
        target?: SelectionStaticProperty,
    ): SelectionStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new SelectionStaticProperty();
        super.fromData(data, instance);
        instance.horizontalRendering = data.horizontalRendering;
        instance.options = __getCopyArrayFn(Option.fromData)(data.options);
        return instance;
    }

    static 'fromDataUnion'(
        data: SelectionStaticPropertyUnion,
    ): SelectionStaticPropertyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.staticproperty.AnyStaticProperty':
                return AnyStaticProperty.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.OneOfStaticProperty':
                return OneOfStaticProperty.fromData(data);
        }
    }
}

export class AnyStaticProperty extends SelectionStaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.AnyStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty';

    static 'fromData'(
        data: AnyStaticProperty,
        target?: AnyStaticProperty,
    ): AnyStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new AnyStaticProperty();
        super.fromData(data, instance);
        return instance;
    }
}

export class OutputStrategy {
    '@class':
        | 'org.apache.streampipes.model.output.AppendOutputStrategy'
        | 'org.apache.streampipes.model.output.CustomOutputStrategy'
        | 'org.apache.streampipes.model.output.CustomTransformOutputStrategy'
        | 'org.apache.streampipes.model.output.FixedOutputStrategy'
        | 'org.apache.streampipes.model.output.KeepOutputStrategy'
        | 'org.apache.streampipes.model.output.ListOutputStrategy'
        | 'org.apache.streampipes.model.output.TransformOutputStrategy'
        | 'org.apache.streampipes.model.output.UserDefinedOutputStrategy';
    'name': string;
    'renameRules': PropertyRenameRule[];

    static 'fromData'(
        data: OutputStrategy,
        target?: OutputStrategy,
    ): OutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new OutputStrategy();
        instance['@class'] = data['@class'];
        instance.name = data.name;
        instance.renameRules = __getCopyArrayFn(PropertyRenameRule.fromData)(
            data.renameRules,
        );
        return instance;
    }

    static 'fromDataUnion'(data: OutputStrategyUnion): OutputStrategyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.output.AppendOutputStrategy':
                return AppendOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.CustomOutputStrategy':
                return CustomOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.CustomTransformOutputStrategy':
                return CustomTransformOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.FixedOutputStrategy':
                return FixedOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.KeepOutputStrategy':
                return KeepOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.ListOutputStrategy':
                return ListOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.TransformOutputStrategy':
                return TransformOutputStrategy.fromData(data);
            case 'org.apache.streampipes.model.output.UserDefinedOutputStrategy':
                return UserDefinedOutputStrategy.fromData(data);
        }
    }
}

export class AppendOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.AppendOutputStrategy';
    'eventProperties': EventPropertyUnion[];

    static 'fromData'(
        data: AppendOutputStrategy,
        target?: AppendOutputStrategy,
    ): AppendOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new AppendOutputStrategy();
        super.fromData(data, instance);
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class AssetExportConfiguration {
    adapters: ExportItem[];
    assetId: string;
    assetName: string;
    assets: ExportItem[];
    dashboards: ExportItem[];
    dataLakeMeasures: ExportItem[];
    dataSources: ExportItem[];
    dataViews: ExportItem[];
    files: ExportItem[];
    genericStorageDocuments: ExportItem[];
    labels: ExportItem[];
    overrideBrokerSettings: boolean;
    overwriteExistingDocuments: boolean;
    pipelines: ExportItem[];
    sites: ExportItem[];

    static fromData(
        data: AssetExportConfiguration,
        target?: AssetExportConfiguration,
    ): AssetExportConfiguration {
        if (!data) {
            return data;
        }
        const instance = target || new AssetExportConfiguration();
        instance.adapters = __getCopyArrayFn(ExportItem.fromData)(
            data.adapters,
        );
        instance.assetId = data.assetId;
        instance.assetName = data.assetName;
        instance.assets = __getCopyArrayFn(ExportItem.fromData)(data.assets);
        instance.dashboards = __getCopyArrayFn(ExportItem.fromData)(
            data.dashboards,
        );
        instance.dataLakeMeasures = __getCopyArrayFn(ExportItem.fromData)(
            data.dataLakeMeasures,
        );
        instance.dataSources = __getCopyArrayFn(ExportItem.fromData)(
            data.dataSources,
        );
        instance.dataViews = __getCopyArrayFn(ExportItem.fromData)(
            data.dataViews,
        );
        instance.files = __getCopyArrayFn(ExportItem.fromData)(data.files);
        instance.genericStorageDocuments = __getCopyArrayFn(
            ExportItem.fromData,
        )(data.genericStorageDocuments);
        instance.labels = __getCopyArrayFn(ExportItem.fromData)(data.labels);
        instance.overrideBrokerSettings = data.overrideBrokerSettings;
        instance.overwriteExistingDocuments = data.overwriteExistingDocuments;
        instance.pipelines = __getCopyArrayFn(ExportItem.fromData)(
            data.pipelines,
        );
        instance.sites = __getCopyArrayFn(ExportItem.fromData)(data.sites);
        return instance;
    }
}

export class AssetLink {
    editingDisabled: boolean;
    linkLabel: string;
    linkType: string;
    navigationActive: boolean;
    queryHint: string;
    resourceId: string;

    static fromData(data: AssetLink, target?: AssetLink): AssetLink {
        if (!data) {
            return data;
        }
        const instance = target || new AssetLink();
        instance.editingDisabled = data.editingDisabled;
        instance.linkLabel = data.linkLabel;
        instance.linkType = data.linkType;
        instance.navigationActive = data.navigationActive;
        instance.queryHint = data.queryHint;
        instance.resourceId = data.resourceId;
        return instance;
    }
}

export class AssetLocation {
    coordinates: LatLng;
    zoom: number;

    static fromData(
        data: AssetLocation,
        target?: AssetLocation,
    ): AssetLocation {
        if (!data) {
            return data;
        }
        const instance = target || new AssetLocation();
        instance.coordinates = LatLng.fromData(data.coordinates);
        instance.zoom = data.zoom;
        return instance;
    }
}

export class AssetSite {
    area: string;
    hasExactLocation: boolean;
    location: AssetLocation;
    siteId: string;

    static fromData(data: AssetSite, target?: AssetSite): AssetSite {
        if (!data) {
            return data;
        }
        const instance = target || new AssetSite();
        instance.area = data.area;
        instance.hasExactLocation = data.hasExactLocation;
        instance.location = AssetLocation.fromData(data.location);
        instance.siteId = data.siteId;
        return instance;
    }
}

export class AssetType {
    assetIcon: string;
    assetIconColor: string;
    assetTypeCategory: string;
    assetTypeLabel: string;
    isa95AssetType: Isa95Type;

    static fromData(data: AssetType, target?: AssetType): AssetType {
        if (!data) {
            return data;
        }
        const instance = target || new AssetType();
        instance.assetIcon = data.assetIcon;
        instance.assetIconColor = data.assetIconColor;
        instance.assetTypeCategory = data.assetTypeCategory;
        instance.assetTypeLabel = data.assetTypeLabel;
        instance.isa95AssetType = data.isa95AssetType;
        return instance;
    }
}

export class CanvasPosition {
    x: number;
    y: number;

    static fromData(
        data: CanvasPosition,
        target?: CanvasPosition,
    ): CanvasPosition {
        if (!data) {
            return data;
        }
        const instance = target || new CanvasPosition();
        instance.x = data.x;
        instance.y = data.y;
        return instance;
    }
}

export class Certificate implements Storable {
    algorithm: string;
    associatedResourceIds: string[];
    basicConstraints: string;
    certificateDerBase64: string;
    elementId: string;
    extendedKeyUsages: string[];
    issuerDn: string;
    keyUsages: string[];
    notAfter: string;
    notBefore: string;
    rev: string;
    serialNumber: string;
    sigAlgName: string;
    state: CertificateState;
    subjectAlternativeNames: string[];
    subjectDn: string;
    thumbprint: string;

    static fromData(data: Certificate, target?: Certificate): Certificate {
        if (!data) {
            return data;
        }
        const instance = target || new Certificate();
        instance.algorithm = data.algorithm;
        instance.associatedResourceIds = __getCopyArrayFn(__identity<string>())(
            data.associatedResourceIds,
        );
        instance.basicConstraints = data.basicConstraints;
        instance.certificateDerBase64 = data.certificateDerBase64;
        instance.elementId = data.elementId;
        instance.extendedKeyUsages = __getCopyArrayFn(__identity<string>())(
            data.extendedKeyUsages,
        );
        instance.issuerDn = data.issuerDn;
        instance.keyUsages = __getCopyArrayFn(__identity<string>())(
            data.keyUsages,
        );
        instance.notAfter = data.notAfter;
        instance.notBefore = data.notBefore;
        instance.rev = data.rev;
        instance.serialNumber = data.serialNumber;
        instance.sigAlgName = data.sigAlgName;
        instance.state = data.state;
        instance.subjectAlternativeNames = __getCopyArrayFn(
            __identity<string>(),
        )(data.subjectAlternativeNames);
        instance.subjectDn = data.subjectDn;
        instance.thumbprint = data.thumbprint;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class ChangeDatatypeTransformationRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.ChangeDatatypeTransformationRuleDescription';
    'originalDatatypeXsd': string;
    'runtimeKey': string;
    'targetDatatypeXsd': string;

    static 'fromData'(
        data: ChangeDatatypeTransformationRuleDescription,
        target?: ChangeDatatypeTransformationRuleDescription,
    ): ChangeDatatypeTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance =
            target || new ChangeDatatypeTransformationRuleDescription();
        super.fromData(data, instance);
        instance.originalDatatypeXsd = data.originalDatatypeXsd;
        instance.runtimeKey = data.runtimeKey;
        instance.targetDatatypeXsd = data.targetDatatypeXsd;
        return instance;
    }
}

export class ChartSchemaUpdateInfo {
    affectedFields: string[];
    canAutoMigrate: boolean;
    chartId: string;
    chartTitle: string;
    measureName: string;

    static fromData(
        data: ChartSchemaUpdateInfo,
        target?: ChartSchemaUpdateInfo,
    ): ChartSchemaUpdateInfo {
        if (!data) {
            return data;
        }
        const instance = target || new ChartSchemaUpdateInfo();
        instance.affectedFields = __getCopyArrayFn(__identity<string>())(
            data.affectedFields,
        );
        instance.canAutoMigrate = data.canAutoMigrate;
        instance.chartId = data.chartId;
        instance.chartTitle = data.chartTitle;
        instance.measureName = data.measureName;
        return instance;
    }
}

export class CodeInputStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.CodeInputStaticProperty';
    'codeTemplate': string;
    'language': string;
    'value': string;

    static 'fromData'(
        data: CodeInputStaticProperty,
        target?: CodeInputStaticProperty,
    ): CodeInputStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new CodeInputStaticProperty();
        super.fromData(data, instance);
        instance.codeTemplate = data.codeTemplate;
        instance.language = data.language;
        instance.value = data.value;
        return instance;
    }
}

export class CollectionStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.CollectionStaticProperty';
    'memberType': string;
    'members': StaticPropertyUnion[];
    'staticPropertyTemplate': StaticPropertyUnion;

    static 'fromData'(
        data: CollectionStaticProperty,
        target?: CollectionStaticProperty,
    ): CollectionStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new CollectionStaticProperty();
        super.fromData(data, instance);
        instance.memberType = data.memberType;
        instance.members = __getCopyArrayFn(StaticProperty.fromDataUnion)(
            data.members,
        );
        instance.staticPropertyTemplate = StaticProperty.fromDataUnion(
            data.staticPropertyTemplate,
        );
        return instance;
    }
}

export class ColorPickerStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.ColorPickerStaticProperty';
    'selectedColor': string;

    static 'fromData'(
        data: ColorPickerStaticProperty,
        target?: ColorPickerStaticProperty,
    ): ColorPickerStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new ColorPickerStaticProperty();
        super.fromData(data, instance);
        instance.selectedColor = data.selectedColor;
        return instance;
    }
}

export class CompactAdapter {
    appId: string;
    configuration: { [index: string]: any }[];
    createOptions: CreateOptions;
    description: string;
    id: string;
    name: string;
    schema: { [index: string]: CompactEventProperty };
    transformationConfig: TransformationConfig;

    static fromData(
        data: CompactAdapter,
        target?: CompactAdapter,
    ): CompactAdapter {
        if (!data) {
            return data;
        }
        const instance = target || new CompactAdapter();
        instance.appId = data.appId;
        instance.configuration = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.configuration);
        instance.createOptions = CreateOptions.fromData(data.createOptions);
        instance.description = data.description;
        instance.id = data.id;
        instance.name = data.name;
        instance.schema = __getCopyObjectFn(CompactEventProperty.fromData)(
            data.schema,
        );
        instance.transformationConfig = TransformationConfig.fromData(
            data.transformationConfig,
        );
        return instance;
    }
}

export class CompactEventProperty {
    additionalMetadata: { [index: string]: any };
    description: string;
    label: string;
    propertyScope: string;
    semanticType: string;

    static fromData(
        data: CompactEventProperty,
        target?: CompactEventProperty,
    ): CompactEventProperty {
        if (!data) {
            return data;
        }
        const instance = target || new CompactEventProperty();
        instance.additionalMetadata = __getCopyObjectFn(__identity<any>())(
            data.additionalMetadata,
        );
        instance.description = data.description;
        instance.label = data.label;
        instance.propertyScope = data.propertyScope;
        instance.semanticType = data.semanticType;
        return instance;
    }
}

export class CompactPipeline {
    createOptions: CreateOptions;
    description: string;
    id: string;
    name: string;
    pipelineElements: CompactPipelineElement[];

    static fromData(
        data: CompactPipeline,
        target?: CompactPipeline,
    ): CompactPipeline {
        if (!data) {
            return data;
        }
        const instance = target || new CompactPipeline();
        instance.createOptions = CreateOptions.fromData(data.createOptions);
        instance.description = data.description;
        instance.id = data.id;
        instance.name = data.name;
        instance.pipelineElements = __getCopyArrayFn(
            CompactPipelineElement.fromData,
        )(data.pipelineElements);
        return instance;
    }
}

export class CompactPipelineElement {
    configuration: { [index: string]: any }[];
    connectedTo: string[];
    id: string;
    output: OutputConfiguration;
    ref: string;
    type: string;

    static fromData(
        data: CompactPipelineElement,
        target?: CompactPipelineElement,
    ): CompactPipelineElement {
        if (!data) {
            return data;
        }
        const instance = target || new CompactPipelineElement();
        instance.configuration = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.configuration);
        instance.connectedTo = __getCopyArrayFn(__identity<string>())(
            data.connectedTo,
        );
        instance.id = data.id;
        instance.output = OutputConfiguration.fromData(data.output);
        instance.ref = data.ref;
        instance.type = data.type;
        return instance;
    }
}

export class CompactPipelineTemplate implements Storable {
    description: string;
    elementId: string;
    name: string;
    pipeline: CompactPipelineElement[];
    placeholders: PipelinePlaceholders;
    rev: string;

    static fromData(
        data: CompactPipelineTemplate,
        target?: CompactPipelineTemplate,
    ): CompactPipelineTemplate {
        if (!data) {
            return data;
        }
        const instance = target || new CompactPipelineTemplate();
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.name = data.name;
        instance.pipeline = __getCopyArrayFn(CompactPipelineElement.fromData)(
            data.pipeline,
        );
        instance.placeholders = PipelinePlaceholders.fromData(
            data.placeholders,
        );
        instance.rev = data.rev;
        return instance;
    }
}

export class ConfigItem {
    configurationScope: ConfigurationScope;
    description: string;
    key: string;
    password: boolean;
    value: string;
    valueType: string;

    static fromData(data: ConfigItem, target?: ConfigItem): ConfigItem {
        if (!data) {
            return data;
        }
        const instance = target || new ConfigItem();
        instance.configurationScope = data.configurationScope;
        instance.description = data.description;
        instance.key = data.key;
        instance.password = data.password;
        instance.value = data.value;
        instance.valueType = data.valueType;
        return instance;
    }
}

export class ConnectTransformationScriptTemplate implements Storable {
    appDocType: string;
    code: string;
    description: string;
    elementId: string;
    language: string;
    name: string;
    rev: string;

    static fromData(
        data: ConnectTransformationScriptTemplate,
        target?: ConnectTransformationScriptTemplate,
    ): ConnectTransformationScriptTemplate {
        if (!data) {
            return data;
        }
        const instance = target || new ConnectTransformationScriptTemplate();
        instance.appDocType = data.appDocType;
        instance.code = data.code;
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.language = data.language;
        instance.name = data.name;
        instance.rev = data.rev;
        return instance;
    }
}

export class MessagesInfo {
    groupId: string;
    topicName: string;

    static fromData(data: MessagesInfo, target?: MessagesInfo): MessagesInfo {
        if (!data) {
            return data;
        }
        const instance = target || new MessagesInfo();
        instance.groupId = data.groupId;
        instance.topicName = data.topicName;
        return instance;
    }
}

export class ConsumedMessagesInfo extends MessagesInfo {
    consumedMessagesSincePipelineStart: number;
    lag: number;
    totalMessagesSincePipelineStart: number;

    static fromData(
        data: ConsumedMessagesInfo,
        target?: ConsumedMessagesInfo,
    ): ConsumedMessagesInfo {
        if (!data) {
            return data;
        }
        const instance = target || new ConsumedMessagesInfo();
        super.fromData(data, instance);
        instance.consumedMessagesSincePipelineStart =
            data.consumedMessagesSincePipelineStart;
        instance.lag = data.lag;
        instance.totalMessagesSincePipelineStart =
            data.totalMessagesSincePipelineStart;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class CorrectionValueTransformationRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.CorrectionValueTransformationRuleDescription';
    'correctionValue': number;
    'operator': string;
    'runtimeKey': string;

    static 'fromData'(
        data: CorrectionValueTransformationRuleDescription,
        target?: CorrectionValueTransformationRuleDescription,
    ): CorrectionValueTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance =
            target || new CorrectionValueTransformationRuleDescription();
        super.fromData(data, instance);
        instance.correctionValue = data.correctionValue;
        instance.operator = data.operator;
        instance.runtimeKey = data.runtimeKey;
        return instance;
    }
}

export class CreateOptions {
    persist: boolean;
    persistDatasetName: string;
    start: boolean;

    static fromData(
        data: CreateOptions,
        target?: CreateOptions,
    ): CreateOptions {
        if (!data) {
            return data;
        }
        const instance = target || new CreateOptions();
        instance.persist = data.persist;
        instance.persistDatasetName = data.persistDatasetName;
        instance.start = data.start;
        return instance;
    }
}

export class CriticalMeasurementFieldChange {
    existingType: string;
    runtimeName: string;
    updatedType: string;

    static fromData(
        data: CriticalMeasurementFieldChange,
        target?: CriticalMeasurementFieldChange,
    ): CriticalMeasurementFieldChange {
        if (!data) {
            return data;
        }
        const instance = target || new CriticalMeasurementFieldChange();
        instance.existingType = data.existingType;
        instance.runtimeName = data.runtimeName;
        instance.updatedType = data.updatedType;
        return instance;
    }
}

export class CustomOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.CustomOutputStrategy';
    'availablePropertyKeys': string[];
    'outputRight': boolean;
    'selectedPropertyKeys': string[];

    static 'fromData'(
        data: CustomOutputStrategy,
        target?: CustomOutputStrategy,
    ): CustomOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new CustomOutputStrategy();
        super.fromData(data, instance);
        instance.availablePropertyKeys = __getCopyArrayFn(__identity<string>())(
            data.availablePropertyKeys,
        );
        instance.outputRight = data.outputRight;
        instance.selectedPropertyKeys = __getCopyArrayFn(__identity<string>())(
            data.selectedPropertyKeys,
        );
        return instance;
    }
}

export class CustomTransformOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.CustomTransformOutputStrategy';
    'eventProperties': EventPropertyUnion[];

    static 'fromData'(
        data: CustomTransformOutputStrategy,
        target?: CustomTransformOutputStrategy,
    ): CustomTransformOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new CustomTransformOutputStrategy();
        super.fromData(data, instance);
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class DashboardEntity implements Storable, SpResource {
    elementId: string;
    metadata: ResourceMetadata;
    rev: string;

    static fromData(
        data: DashboardEntity,
        target?: DashboardEntity,
    ): DashboardEntity {
        if (!data) {
            return data;
        }
        const instance = target || new DashboardEntity();
        instance.elementId = data.elementId;
        instance.metadata = ResourceMetadata.fromData(data.metadata);
        instance.rev = data.rev;
        return instance;
    }
}

export class DashboardItem {
    cols: number;
    component: string;
    dataViewElementId: string;
    h: number;
    id: string;
    name: string;
    rows: number;
    settings: string[];
    timeSettings: { [index: string]: any };
    w: number;
    /**
     * @deprecated since 0.99.0, for removal
     */
    widgetId: string;
    x: number;
    y: number;

    static fromData(
        data: DashboardItem,
        target?: DashboardItem,
    ): DashboardItem {
        if (!data) {
            return data;
        }
        const instance = target || new DashboardItem();
        instance.cols = data.cols;
        instance.component = data.component;
        instance.dataViewElementId = data.dataViewElementId;
        instance.h = data.h;
        instance.id = data.id;
        instance.name = data.name;
        instance.rows = data.rows;
        instance.settings = __getCopyArrayFn(__identity<string>())(
            data.settings,
        );
        instance.timeSettings = __getCopyObjectFn(__identity<any>())(
            data.timeSettings,
        );
        instance.w = data.w;
        instance.widgetId = data.widgetId;
        instance.x = data.x;
        instance.y = data.y;
        return instance;
    }
}

export class DashboardModel implements Storable, SpResource {
    couchDbId: string;
    dashboardGeneralSettings: { [index: string]: any };
    dashboardLiveSettings: { [index: string]: any };
    dashboardTimeSettings: { [index: string]: any };
    description: string;
    displayHeader: boolean;
    elementId: string;
    gridColumns: number;
    id: string;
    metadata: ResourceMetadata;
    name: string;
    rev: string;
    widgets: DashboardItem[];

    static fromData(
        data: DashboardModel,
        target?: DashboardModel,
    ): DashboardModel {
        if (!data) {
            return data;
        }
        const instance = target || new DashboardModel();
        instance.couchDbId = data.couchDbId;
        instance.dashboardGeneralSettings = __getCopyObjectFn(
            __identity<any>(),
        )(data.dashboardGeneralSettings);
        instance.dashboardLiveSettings = __getCopyObjectFn(__identity<any>())(
            data.dashboardLiveSettings,
        );
        instance.dashboardTimeSettings = __getCopyObjectFn(__identity<any>())(
            data.dashboardTimeSettings,
        );
        instance.description = data.description;
        instance.displayHeader = data.displayHeader;
        instance.elementId = data.elementId;
        instance.gridColumns = data.gridColumns;
        instance.id = data.id;
        instance.metadata = ResourceMetadata.fromData(data.metadata);
        instance.name = data.name;
        instance.rev = data.rev;
        instance.widgets = __getCopyArrayFn(DashboardItem.fromData)(
            data.widgets,
        );
        return instance;
    }
}

export class DataExplorerWidgetModel extends DashboardEntity {
    affectedSchemaUpdateFields: string[];
    baseAppearanceConfig: { [index: string]: any };
    dataConfig: { [index: string]: any };
    healthStatus: DataExplorerWidgetHealthStatus;
    timeSettings: { [index: string]: any };
    visualizationConfig: { [index: string]: any };
    widgetId: string;
    widgetType: string;

    static fromData(
        data: DataExplorerWidgetModel,
        target?: DataExplorerWidgetModel,
    ): DataExplorerWidgetModel {
        if (!data) {
            return data;
        }
        const instance = target || new DataExplorerWidgetModel();
        super.fromData(data, instance);
        instance.affectedSchemaUpdateFields = __getCopyArrayFn(
            __identity<string>(),
        )(data.affectedSchemaUpdateFields);
        instance.baseAppearanceConfig = __getCopyObjectFn(__identity<any>())(
            data.baseAppearanceConfig,
        );
        instance.dataConfig = __getCopyObjectFn(__identity<any>())(
            data.dataConfig,
        );
        instance.healthStatus = data.healthStatus;
        instance.timeSettings = __getCopyObjectFn(__identity<any>())(
            data.timeSettings,
        );
        instance.visualizationConfig = __getCopyObjectFn(__identity<any>())(
            data.visualizationConfig,
        );
        instance.widgetId = data.widgetId;
        instance.widgetType = data.widgetType;
        return instance;
    }
}

export class InvocableStreamPipesEntity
    extends VersionedNamedStreamPipesEntity
    implements EndpointSelectable
{
    '@class':
        | 'org.apache.streampipes.model.base.InvocableStreamPipesEntity'
        | 'org.apache.streampipes.model.graph.DataSinkInvocation'
        | 'org.apache.streampipes.model.graph.DataProcessorInvocation';
    'belongsTo': string;
    'configured': boolean;
    'correspondingPipeline': string;
    'correspondingUser': string;
    'detachPath': string;
    'inputStreams': SpDataStream[];
    'selectedEndpointUrl': string;
    'selectedServiceId': string;
    'serviceTagPrefix': SpServiceTagPrefix;
    'staticProperties': StaticPropertyUnion[];
    'streamRequirements': SpDataStream[];
    'uncompleted': boolean;

    static 'fromData'(
        data: InvocableStreamPipesEntity,
        target?: InvocableStreamPipesEntity,
    ): InvocableStreamPipesEntity {
        if (!data) {
            return data;
        }
        const instance = target || new InvocableStreamPipesEntity();
        super.fromData(data, instance);
        instance.belongsTo = data.belongsTo;
        instance.configured = data.configured;
        instance.correspondingPipeline = data.correspondingPipeline;
        instance.correspondingUser = data.correspondingUser;
        instance.detachPath = data.detachPath;
        instance.inputStreams = __getCopyArrayFn(SpDataStream.fromData)(
            data.inputStreams,
        );
        instance.selectedEndpointUrl = data.selectedEndpointUrl;
        instance.selectedServiceId = data.selectedServiceId;
        instance.serviceTagPrefix = data.serviceTagPrefix;
        instance.staticProperties = __getCopyArrayFn(
            StaticProperty.fromDataUnion,
        )(data.staticProperties);
        instance.streamRequirements = __getCopyArrayFn(SpDataStream.fromData)(
            data.streamRequirements,
        );
        instance.uncompleted = data.uncompleted;
        return instance;
    }
}

export class DataProcessorInvocation extends InvocableStreamPipesEntity {
    '@class': 'org.apache.streampipes.model.graph.DataProcessorInvocation';
    'category': string[];
    'outputStrategies': OutputStrategyUnion[];
    'outputStream': SpDataStream;

    static 'fromData'(
        data: DataProcessorInvocation,
        target?: DataProcessorInvocation,
    ): DataProcessorInvocation {
        if (!data) {
            return data;
        }
        const instance = target || new DataProcessorInvocation();
        super.fromData(data, instance);
        instance.category = __getCopyArrayFn(__identity<string>())(
            data.category,
        );
        instance.outputStrategies = __getCopyArrayFn(
            OutputStrategy.fromDataUnion,
        )(data.outputStrategies);
        instance.outputStream = SpDataStream.fromData(data.outputStream);
        return instance;
    }
}

export class DataProcessorType {
    code: string;
    description: string;
    label: string;

    static fromData(
        data: DataProcessorType,
        target?: DataProcessorType,
    ): DataProcessorType {
        if (!data) {
            return data;
        }
        const instance = target || new DataProcessorType();
        instance.code = data.code;
        instance.description = data.description;
        instance.label = data.label;
        return instance;
    }
}

export class DataRetentionConfig {
    action: RetentionAction;
    interval: RetentionInterval;
    olderThanDays: number;

    static fromData(
        data: DataRetentionConfig,
        target?: DataRetentionConfig,
    ): DataRetentionConfig {
        if (!data) {
            return data;
        }
        const instance = target || new DataRetentionConfig();
        instance.action = data.action;
        instance.interval = data.interval;
        instance.olderThanDays = data.olderThanDays;
        return instance;
    }
}

export class DataSeries {
    headers: string[];
    rows: any[][];
    tags: { [index: string]: string };
    total: number;

    static fromData(data: DataSeries, target?: DataSeries): DataSeries {
        if (!data) {
            return data;
        }
        const instance = target || new DataSeries();
        instance.headers = __getCopyArrayFn(__identity<string>())(data.headers);
        instance.rows = __getCopyArrayFn(__getCopyArrayFn(__identity<any>()))(
            data.rows,
        );
        instance.tags = __getCopyObjectFn(__identity<string>())(data.tags);
        instance.total = data.total;
        return instance;
    }
}

export class DataSinkInvocation extends InvocableStreamPipesEntity {
    '@class': 'org.apache.streampipes.model.graph.DataSinkInvocation';
    'category': string[];

    static 'fromData'(
        data: DataSinkInvocation,
        target?: DataSinkInvocation,
    ): DataSinkInvocation {
        if (!data) {
            return data;
        }
        const instance = target || new DataSinkInvocation();
        super.fromData(data, instance);
        instance.category = __getCopyArrayFn(__identity<string>())(
            data.category,
        );
        return instance;
    }
}

export class DataSinkType {
    code: string;
    description: string;
    label: string;

    static fromData(data: DataSinkType, target?: DataSinkType): DataSinkType {
        if (!data) {
            return data;
        }
        const instance = target || new DataSinkType();
        instance.code = data.code;
        instance.description = data.description;
        instance.label = data.label;
        return instance;
    }
}

export class DatasetMetadata implements Storable {
    '@class': 'org.apache.streampipes.model.dataset.DatasetMetadata';
    'description': string;
    'elementId': string;
    'eventSchema': EventSchema;
    'measureName': string;
    'pipelineId': string;
    'pipelineName': string;
    'retentionTime': RetentionTimeConfig;
    'rev': string;
    'schemaUpdateStrategy': DatasetMetadataSchemaUpdateStrategy;
    'schemaVersion': string;
    'storageName': string;
    'timestampField': string;

    static 'fromData'(
        data: DatasetMetadata,
        target?: DatasetMetadata,
    ): DatasetMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new DatasetMetadata();
        instance['@class'] = data['@class'];
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.eventSchema = EventSchema.fromData(data.eventSchema);
        instance.measureName = data.measureName;
        instance.pipelineId = data.pipelineId;
        instance.pipelineName = data.pipelineName;
        instance.retentionTime = RetentionTimeConfig.fromData(
            data.retentionTime,
        );
        instance.rev = data.rev;
        instance.schemaUpdateStrategy = data.schemaUpdateStrategy;
        instance.schemaVersion = data.schemaVersion;
        instance.storageName = data.storageName;
        instance.timestampField = data.timestampField;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class SchemaTransformationRuleDescription extends TransformationRuleDescription {
    '@class':
        | 'org.apache.streampipes.model.connect.rules.schema.SchemaTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.DeleteRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.RenameRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.schema.MoveRuleDescription';

    static 'fromData'(
        data: SchemaTransformationRuleDescription,
        target?: SchemaTransformationRuleDescription,
    ): SchemaTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new SchemaTransformationRuleDescription();
        super.fromData(data, instance);
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class DeleteRuleDescription extends SchemaTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.schema.DeleteRuleDescription';
    'runtimeKey': string;

    static 'fromData'(
        data: DeleteRuleDescription,
        target?: DeleteRuleDescription,
    ): DeleteRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new DeleteRuleDescription();
        super.fromData(data, instance);
        instance.runtimeKey = data.runtimeKey;
        return instance;
    }
}

export class EdgeValidationStatus {
    notifications: Notification[];
    validationStatusType: EdgeValidationStatusType;

    static fromData(
        data: EdgeValidationStatus,
        target?: EdgeValidationStatus,
    ): EdgeValidationStatus {
        if (!data) {
            return data;
        }
        const instance = target || new EdgeValidationStatus();
        instance.notifications = __getCopyArrayFn(Notification.fromData)(
            data.notifications,
        );
        instance.validationStatusType = data.validationStatusType;
        return instance;
    }
}

export class EndpointAttribute {
    key: string;
    label: string;
    value: string;

    static fromData(
        data: EndpointAttribute,
        target?: EndpointAttribute,
    ): EndpointAttribute {
        if (!data) {
            return data;
        }
        const instance = target || new EndpointAttribute();
        instance.key = data.key;
        instance.label = data.label;
        instance.value = data.value;
        return instance;
    }
}

export class EndpointResolutionRequest {
    appId: string;
    modelType: EndpointResolutionModelType;
    staticProperties: StaticPropertyUnion[];

    static fromData(
        data: EndpointResolutionRequest,
        target?: EndpointResolutionRequest,
    ): EndpointResolutionRequest {
        if (!data) {
            return data;
        }
        const instance = target || new EndpointResolutionRequest();
        instance.appId = data.appId;
        instance.modelType = data.modelType;
        instance.staticProperties = __getCopyArrayFn(
            StaticProperty.fromDataUnion,
        )(data.staticProperties);
        return instance;
    }
}

export class EndpointResolutionResponse {
    endpoints: ExternalEndpoint[];
    supported: boolean;

    static fromData(
        data: EndpointResolutionResponse,
        target?: EndpointResolutionResponse,
    ): EndpointResolutionResponse {
        if (!data) {
            return data;
        }
        const instance = target || new EndpointResolutionResponse();
        instance.endpoints = __getCopyArrayFn(ExternalEndpoint.fromData)(
            data.endpoints,
        );
        instance.supported = data.supported;
        return instance;
    }
}

export class EndpointResolutionResult implements Storable {
    appId: string;
    checkedAt: number;
    elementId: string;
    endpoints: ExternalEndpoint[];
    error: string;
    resolvedAt: number;
    resourceId: string;
    resourceRev: string;
    resourceType: EndpointResolutionModelType;
    rev: string;
    sinkElementId: string;
    status: EndpointResolutionStatus;
    version: number;

    static fromData(
        data: EndpointResolutionResult,
        target?: EndpointResolutionResult,
    ): EndpointResolutionResult {
        if (!data) {
            return data;
        }
        const instance = target || new EndpointResolutionResult();
        instance.appId = data.appId;
        instance.checkedAt = data.checkedAt;
        instance.elementId = data.elementId;
        instance.endpoints = __getCopyArrayFn(ExternalEndpoint.fromData)(
            data.endpoints,
        );
        instance.error = data.error;
        instance.resolvedAt = data.resolvedAt;
        instance.resourceId = data.resourceId;
        instance.resourceRev = data.resourceRev;
        instance.resourceType = data.resourceType;
        instance.rev = data.rev;
        instance.sinkElementId = data.sinkElementId;
        instance.status = data.status;
        instance.version = data.version;
        return instance;
    }
}

export interface EndpointSelectable {
    correspondingPipeline: string;
    detachPath: string;
    name: string;
    selectedEndpointUrl: string;
    selectedServiceId: string;
}

export class ValueSpecification {
    '@class':
        | 'org.apache.streampipes.model.schema.QuantitativeValue'
        | 'org.apache.streampipes.model.schema.Enumeration';

    static 'fromData'(
        data: ValueSpecification,
        target?: ValueSpecification,
    ): ValueSpecification {
        if (!data) {
            return data;
        }
        const instance = target || new ValueSpecification();
        instance['@class'] = data['@class'];
        return instance;
    }

    static 'fromDataUnion'(
        data: ValueSpecificationUnion,
    ): ValueSpecificationUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.schema.QuantitativeValue':
                return QuantitativeValue.fromData(data);
            case 'org.apache.streampipes.model.schema.Enumeration':
                return Enumeration.fromData(data);
        }
    }
}

export class Enumeration extends ValueSpecification {
    '@class': 'org.apache.streampipes.model.schema.Enumeration';
    'description': string;
    'label': string;
    'runtimeValues': string[];

    static 'fromData'(data: Enumeration, target?: Enumeration): Enumeration {
        if (!data) {
            return data;
        }
        const instance = target || new Enumeration();
        super.fromData(data, instance);
        instance.description = data.description;
        instance.label = data.label;
        instance.runtimeValues = __getCopyArrayFn(__identity<string>())(
            data.runtimeValues,
        );
        return instance;
    }
}

export class Message {
    elementName: string;
    notifications: Notification[];
    success: boolean;

    static fromData(data: Message, target?: Message): Message {
        if (!data) {
            return data;
        }
        const instance = target || new Message();
        instance.elementName = data.elementName;
        instance.notifications = __getCopyArrayFn(Notification.fromData)(
            data.notifications,
        );
        instance.success = data.success;
        return instance;
    }
}

export class ErrorMessage extends Message {
    static fromData(data: ErrorMessage, target?: ErrorMessage): ErrorMessage {
        if (!data) {
            return data;
        }
        const instance = target || new ErrorMessage();
        super.fromData(data, instance);
        return instance;
    }
}

export class EventGrounding {
    transportProtocols: TransportProtocolUnion[];

    static fromData(
        data: EventGrounding,
        target?: EventGrounding,
    ): EventGrounding {
        if (!data) {
            return data;
        }
        const instance = target || new EventGrounding();
        instance.transportProtocols = __getCopyArrayFn(
            TransportProtocol.fromDataUnion,
        )(data.transportProtocols);
        return instance;
    }
}

export class EventProperty {
    '@class':
        | 'org.apache.streampipes.model.schema.EventPropertyList'
        | 'org.apache.streampipes.model.schema.EventPropertyNested'
        | 'org.apache.streampipes.model.schema.EventPropertyPrimitive';
    'additionalMetadata': { [index: string]: any };
    'description': string;
    'elementId': string;
    'label': string;
    'propertyScope': string;
    'runtimeId': string;
    'runtimeName': string;
    'semanticType': string;

    static 'fromData'(
        data: EventProperty,
        target?: EventProperty,
    ): EventProperty {
        if (!data) {
            return data;
        }
        const instance = target || new EventProperty();
        instance['@class'] = data['@class'];
        instance.additionalMetadata = __getCopyObjectFn(__identity<any>())(
            data.additionalMetadata,
        );
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.label = data.label;
        instance.propertyScope = data.propertyScope;
        instance.runtimeId = data.runtimeId;
        instance.runtimeName = data.runtimeName;
        instance.semanticType = data.semanticType;
        return instance;
    }

    static 'fromDataUnion'(data: EventPropertyUnion): EventPropertyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.schema.EventPropertyList':
                return EventPropertyList.fromData(data);
            case 'org.apache.streampipes.model.schema.EventPropertyNested':
                return EventPropertyNested.fromData(data);
            case 'org.apache.streampipes.model.schema.EventPropertyPrimitive':
                return EventPropertyPrimitive.fromData(data);
        }
    }
}

export class EventPropertyList extends EventProperty {
    '@class': 'org.apache.streampipes.model.schema.EventPropertyList';
    'eventProperty': EventPropertyUnion;

    static 'fromData'(
        data: EventPropertyList,
        target?: EventPropertyList,
    ): EventPropertyList {
        if (!data) {
            return data;
        }
        const instance = target || new EventPropertyList();
        super.fromData(data, instance);
        instance.eventProperty = EventProperty.fromDataUnion(
            data.eventProperty,
        );
        return instance;
    }
}

export class EventPropertyNested extends EventProperty {
    '@class': 'org.apache.streampipes.model.schema.EventPropertyNested';
    'eventProperties': EventPropertyUnion[];

    static 'fromData'(
        data: EventPropertyNested,
        target?: EventPropertyNested,
    ): EventPropertyNested {
        if (!data) {
            return data;
        }
        const instance = target || new EventPropertyNested();
        super.fromData(data, instance);
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class EventPropertyPrimitive extends EventProperty {
    '@class': 'org.apache.streampipes.model.schema.EventPropertyPrimitive';
    'measurementUnit': string;
    'runtimeType': string;
    'valueSpecification': ValueSpecificationUnion;

    static 'fromData'(
        data: EventPropertyPrimitive,
        target?: EventPropertyPrimitive,
    ): EventPropertyPrimitive {
        if (!data) {
            return data;
        }
        const instance = target || new EventPropertyPrimitive();
        super.fromData(data, instance);
        instance.measurementUnit = data.measurementUnit;
        instance.runtimeType = data.runtimeType;
        instance.valueSpecification = ValueSpecification.fromDataUnion(
            data.valueSpecification,
        );
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class StreamTransformationRuleDescription extends TransformationRuleDescription {
    '@class':
        | 'org.apache.streampipes.model.connect.rules.stream.StreamTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.stream.EventRateTransformationRuleDescription'
        | 'org.apache.streampipes.model.connect.rules.stream.RemoveDuplicatesTransformationRuleDescription';

    static 'fromData'(
        data: StreamTransformationRuleDescription,
        target?: StreamTransformationRuleDescription,
    ): StreamTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new StreamTransformationRuleDescription();
        super.fromData(data, instance);
        return instance;
    }

    static 'fromDataUnion'(
        data: StreamTransformationRuleDescriptionUnion,
    ): StreamTransformationRuleDescriptionUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.connect.rules.stream.EventRateTransformationRuleDescription':
                return EventRateTransformationRuleDescription.fromData(data);
            case 'org.apache.streampipes.model.connect.rules.stream.RemoveDuplicatesTransformationRuleDescription':
                return RemoveDuplicatesTransformationRuleDescription.fromData(
                    data,
                );
        }
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class EventRateTransformationRuleDescription extends StreamTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.stream.EventRateTransformationRuleDescription';
    'aggregationTimeWindow': number;
    'aggregationType': string;

    static 'fromData'(
        data: EventRateTransformationRuleDescription,
        target?: EventRateTransformationRuleDescription,
    ): EventRateTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new EventRateTransformationRuleDescription();
        super.fromData(data, instance);
        instance.aggregationTimeWindow = data.aggregationTimeWindow;
        instance.aggregationType = data.aggregationType;
        return instance;
    }
}

export class EventSchema {
    eventProperties: EventPropertyUnion[];

    static fromData(data: EventSchema, target?: EventSchema): EventSchema {
        if (!data) {
            return data;
        }
        const instance = target || new EventSchema();
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class ExportConfig {
    csvDelimiter: string;
    format: string;
    headerColumnName: string;
    missingValueBehaviour: string;

    static fromData(data: ExportConfig, target?: ExportConfig): ExportConfig {
        if (!data) {
            return data;
        }
        const instance = target || new ExportConfig();
        instance.csvDelimiter = data.csvDelimiter;
        instance.format = data.format;
        instance.headerColumnName = data.headerColumnName;
        instance.missingValueBehaviour = data.missingValueBehaviour;
        return instance;
    }
}

export class ExportConfiguration {
    assetExportConfiguration: AssetExportConfiguration[];
    genericStorageAppDocTypes: ExportItem[];
    genericStorageDocuments: ExportItem[];

    static fromData(
        data: ExportConfiguration,
        target?: ExportConfiguration,
    ): ExportConfiguration {
        if (!data) {
            return data;
        }
        const instance = target || new ExportConfiguration();
        instance.assetExportConfiguration = __getCopyArrayFn(
            AssetExportConfiguration.fromData,
        )(data.assetExportConfiguration);
        instance.genericStorageAppDocTypes = __getCopyArrayFn(
            ExportItem.fromData,
        )(data.genericStorageAppDocTypes);
        instance.genericStorageDocuments = __getCopyArrayFn(
            ExportItem.fromData,
        )(data.genericStorageDocuments);
        return instance;
    }
}

export class ExportItem {
    category: string;
    label: string;
    resourceId: string;
    selected: boolean;

    static fromData(data: ExportItem, target?: ExportItem): ExportItem {
        if (!data) {
            return data;
        }
        const instance = target || new ExportItem();
        instance.category = data.category;
        instance.label = data.label;
        instance.resourceId = data.resourceId;
        instance.selected = data.selected;
        return instance;
    }
}

export class ExportProviderSettings {
    accessKey: string;
    awsRegion: string;
    bucketName: string;
    endPoint: string;
    providerId: string;
    providerType: ProviderType;
    secretEncrypted: boolean;
    secretKey: string;

    static fromData(
        data: ExportProviderSettings,
        target?: ExportProviderSettings,
    ): ExportProviderSettings {
        if (!data) {
            return data;
        }
        const instance = target || new ExportProviderSettings();
        instance.accessKey = data.accessKey;
        instance.awsRegion = data.awsRegion;
        instance.bucketName = data.bucketName;
        instance.endPoint = data.endPoint;
        instance.providerId = data.providerId;
        instance.providerType = data.providerType;
        instance.secretEncrypted = data.secretEncrypted;
        instance.secretKey = data.secretKey;
        return instance;
    }
}

export class ExtensionDeploymentConfiguration {
    desiredServiceTags: SpServiceTag[];
    selectedEndpointUrl: string;

    static fromData(
        data: ExtensionDeploymentConfiguration,
        target?: ExtensionDeploymentConfiguration,
    ): ExtensionDeploymentConfiguration {
        if (!data) {
            return data;
        }
        const instance = target || new ExtensionDeploymentConfiguration();
        instance.desiredServiceTags = __getCopyArrayFn(SpServiceTag.fromData)(
            data.desiredServiceTags,
        );
        instance.selectedEndpointUrl = data.selectedEndpointUrl;
        return instance;
    }
}

export class ExtensionItemDescription {
    appId: string;
    available: boolean;
    description: string;
    editable: boolean;
    elementId: string;
    includesDocs: boolean;
    includesIcon: boolean;
    installed: boolean;
    name: string;
    serviceTagPrefix: SpServiceTagPrefix;

    static fromData(
        data: ExtensionItemDescription,
        target?: ExtensionItemDescription,
    ): ExtensionItemDescription {
        if (!data) {
            return data;
        }
        const instance = target || new ExtensionItemDescription();
        instance.appId = data.appId;
        instance.available = data.available;
        instance.description = data.description;
        instance.editable = data.editable;
        instance.elementId = data.elementId;
        instance.includesDocs = data.includesDocs;
        instance.includesIcon = data.includesIcon;
        instance.installed = data.installed;
        instance.name = data.name;
        instance.serviceTagPrefix = data.serviceTagPrefix;
        return instance;
    }
}

export class ExtensionItemInstallationRequest {
    appId: string;
    publicElement: boolean;
    serviceTagPrefix: SpServiceTagPrefix;

    static fromData(
        data: ExtensionItemInstallationRequest,
        target?: ExtensionItemInstallationRequest,
    ): ExtensionItemInstallationRequest {
        if (!data) {
            return data;
        }
        const instance = target || new ExtensionItemInstallationRequest();
        instance.appId = data.appId;
        instance.publicElement = data.publicElement;
        instance.serviceTagPrefix = data.serviceTagPrefix;
        return instance;
    }
}

export class ExternalEndpoint {
    attributes: EndpointAttribute[];
    direction: EndpointDirection;
    protocol: string;
    uri: string;

    static fromData(
        data: ExternalEndpoint,
        target?: ExternalEndpoint,
    ): ExternalEndpoint {
        if (!data) {
            return data;
        }
        const instance = target || new ExternalEndpoint();
        instance.attributes = __getCopyArrayFn(EndpointAttribute.fromData)(
            data.attributes,
        );
        instance.direction = data.direction;
        instance.protocol = data.protocol;
        instance.uri = data.uri;
        return instance;
    }
}

export class FieldStatusInfo {
    additionalInfo: string;
    fieldStatus: FieldStatus;

    static fromData(
        data: FieldStatusInfo,
        target?: FieldStatusInfo,
    ): FieldStatusInfo {
        if (!data) {
            return data;
        }
        const instance = target || new FieldStatusInfo();
        instance.additionalInfo = data.additionalInfo;
        instance.fieldStatus = data.fieldStatus;
        return instance;
    }
}

export class FileMetadata implements Storable {
    createdAt: number;
    createdByUser: string;
    elementId: string;
    fileId: string;
    filename: string;
    filetype: string;
    lastModified: number;
    rev: string;

    static fromData(data: FileMetadata, target?: FileMetadata): FileMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new FileMetadata();
        instance.createdAt = data.createdAt;
        instance.createdByUser = data.createdByUser;
        instance.elementId = data.elementId;
        instance.fileId = data.fileId;
        instance.filename = data.filename;
        instance.filetype = data.filetype;
        instance.lastModified = data.lastModified;
        instance.rev = data.rev;
        return instance;
    }
}

export class FileStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.FileStaticProperty';
    'endpointUrl': string;
    'locationPath': string;
    'requiredFiletypes': string[];

    static 'fromData'(
        data: FileStaticProperty,
        target?: FileStaticProperty,
    ): FileStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new FileStaticProperty();
        super.fromData(data, instance);
        instance.endpointUrl = data.endpointUrl;
        instance.locationPath = data.locationPath;
        instance.requiredFiletypes = __getCopyArrayFn(__identity<string>())(
            data.requiredFiletypes,
        );
        return instance;
    }
}

export class FixedOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.FixedOutputStrategy';
    'eventProperties': EventPropertyUnion[];

    static 'fromData'(
        data: FixedOutputStrategy,
        target?: FixedOutputStrategy,
    ): FixedOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new FixedOutputStrategy();
        super.fromData(data, instance);
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class FreeTextStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.FreeTextStaticProperty';
    'htmlAllowed': boolean;
    'htmlFontFormat': boolean;
    'mapsTo': string;
    'multiLine': boolean;
    'placeholdersSupported': boolean;
    'requiredDatatype': string;
    'requiredDomainProperty': string;
    'value': string;
    'valueSpecification': PropertyValueSpecification;

    static 'fromData'(
        data: FreeTextStaticProperty,
        target?: FreeTextStaticProperty,
    ): FreeTextStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new FreeTextStaticProperty();
        super.fromData(data, instance);
        instance.htmlAllowed = data.htmlAllowed;
        instance.htmlFontFormat = data.htmlFontFormat;
        instance.mapsTo = data.mapsTo;
        instance.multiLine = data.multiLine;
        instance.placeholdersSupported = data.placeholdersSupported;
        instance.requiredDatatype = data.requiredDatatype;
        instance.requiredDomainProperty = data.requiredDomainProperty;
        instance.value = data.value;
        instance.valueSpecification = PropertyValueSpecification.fromData(
            data.valueSpecification,
        );
        return instance;
    }
}

export class FunctionDefinition {
    consumedStreams: string[];
    functionId: FunctionId;

    static fromData(
        data: FunctionDefinition,
        target?: FunctionDefinition,
    ): FunctionDefinition {
        if (!data) {
            return data;
        }
        const instance = target || new FunctionDefinition();
        instance.consumedStreams = __getCopyArrayFn(__identity<string>())(
            data.consumedStreams,
        );
        instance.functionId = FunctionId.fromData(data.functionId);
        return instance;
    }
}

export class FunctionId {
    id: string;
    version: number;

    static fromData(data: FunctionId, target?: FunctionId): FunctionId {
        if (!data) {
            return data;
        }
        const instance = target || new FunctionId();
        instance.id = data.id;
        instance.version = data.version;
        return instance;
    }
}

export class GuessSchema {
    '@class': 'org.apache.streampipes.model.connect.guess.GuessSchema';
    'eventPreview': string[];
    'eventSchema': EventSchema;
    'fieldStatusInfo': { [index: string]: FieldStatusInfo };
    'modifiedRules': TransformationRuleDescriptionUnion[];
    'removedProperties': EventPropertyUnion[];
    'targetSchema': EventSchema;
    'updateNotifications': Notification[];

    static 'fromData'(data: GuessSchema, target?: GuessSchema): GuessSchema {
        if (!data) {
            return data;
        }
        const instance = target || new GuessSchema();
        instance['@class'] = data['@class'];
        instance.eventPreview = __getCopyArrayFn(__identity<string>())(
            data.eventPreview,
        );
        instance.eventSchema = EventSchema.fromData(data.eventSchema);
        instance.fieldStatusInfo = __getCopyObjectFn(FieldStatusInfo.fromData)(
            data.fieldStatusInfo,
        );
        instance.modifiedRules = __getCopyArrayFn(
            TransformationRuleDescription.fromDataUnion,
        )(data.modifiedRules);
        instance.removedProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.removedProperties);
        instance.targetSchema = EventSchema.fromData(data.targetSchema);
        instance.updateNotifications = __getCopyArrayFn(Notification.fromData)(
            data.updateNotifications,
        );
        return instance;
    }
}

export class ImpactItem {
    depth: number;
    node: TopologyNode;
    path: string[];

    static fromData(data: ImpactItem, target?: ImpactItem): ImpactItem {
        if (!data) {
            return data;
        }
        const instance = target || new ImpactItem();
        instance.depth = data.depth;
        instance.node = TopologyNode.fromData(data.node);
        instance.path = __getCopyArrayFn(__identity<string>())(data.path);
        return instance;
    }
}

export class TransportProtocol {
    '@class':
        | 'org.apache.streampipes.model.grounding.KafkaTransportProtocol'
        | 'org.apache.streampipes.model.grounding.MqttTransportProtocol'
        | 'org.apache.streampipes.model.grounding.NatsTransportProtocol'
        | 'org.apache.streampipes.model.grounding.PulsarTransportProtocol';
    'brokerHostname': string;
    'elementId': string;
    'topicDefinition': TopicDefinitionUnion;

    static 'fromData'(
        data: TransportProtocol,
        target?: TransportProtocol,
    ): TransportProtocol {
        if (!data) {
            return data;
        }
        const instance = target || new TransportProtocol();
        instance['@class'] = data['@class'];
        instance.brokerHostname = data.brokerHostname;
        instance.elementId = data.elementId;
        instance.topicDefinition = TopicDefinition.fromDataUnion(
            data.topicDefinition,
        );
        return instance;
    }

    static 'fromDataUnion'(
        data: TransportProtocolUnion,
    ): TransportProtocolUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.grounding.KafkaTransportProtocol':
                return KafkaTransportProtocol.fromData(data);
            case 'org.apache.streampipes.model.grounding.MqttTransportProtocol':
                return MqttTransportProtocol.fromData(data);
            case 'org.apache.streampipes.model.grounding.NatsTransportProtocol':
                return NatsTransportProtocol.fromData(data);
            case 'org.apache.streampipes.model.grounding.PulsarTransportProtocol':
                return PulsarTransportProtocol.fromData(data);
        }
    }
}

export class KafkaTransportProtocol extends TransportProtocol {
    '@class': 'org.apache.streampipes.model.grounding.KafkaTransportProtocol';
    'acks': string;
    'batchSize': string;
    'bootstrapServers': string;
    'groupId': string;
    'kafkaPort': number;
    'lingerMs': number;
    'maxRequestSize': string;
    'messageMaxBytes': string;
    'offset': string;

    static 'fromData'(
        data: KafkaTransportProtocol,
        target?: KafkaTransportProtocol,
    ): KafkaTransportProtocol {
        if (!data) {
            return data;
        }
        const instance = target || new KafkaTransportProtocol();
        super.fromData(data, instance);
        instance.acks = data.acks;
        instance.batchSize = data.batchSize;
        instance.bootstrapServers = data.bootstrapServers;
        instance.groupId = data.groupId;
        instance.kafkaPort = data.kafkaPort;
        instance.lingerMs = data.lingerMs;
        instance.maxRequestSize = data.maxRequestSize;
        instance.messageMaxBytes = data.messageMaxBytes;
        instance.offset = data.offset;
        return instance;
    }
}

export class KeepOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.KeepOutputStrategy';
    'eventName': string;
    'keepBoth': boolean;

    static 'fromData'(
        data: KeepOutputStrategy,
        target?: KeepOutputStrategy,
    ): KeepOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new KeepOutputStrategy();
        super.fromData(data, instance);
        instance.eventName = data.eventName;
        instance.keepBoth = data.keepBoth;
        return instance;
    }
}

export class LatLng {
    latitude: number;
    longitude: number;

    static fromData(data: LatLng, target?: LatLng): LatLng {
        if (!data) {
            return data;
        }
        const instance = target || new LatLng();
        instance.latitude = data.latitude;
        instance.longitude = data.longitude;
        return instance;
    }
}

export class LinkSettings {
    documentationUrl: string;
    showApiDocumentationLinkOnStartScreen: boolean;
    showDocumentationLinkInProfileMenu: boolean;
    showDocumentationLinkOnStartScreen: boolean;
    showSupportUrlOnStartScreen: boolean;
    supportUrl: string;

    static fromData(data: LinkSettings, target?: LinkSettings): LinkSettings {
        if (!data) {
            return data;
        }
        const instance = target || new LinkSettings();
        instance.documentationUrl = data.documentationUrl;
        instance.showApiDocumentationLinkOnStartScreen =
            data.showApiDocumentationLinkOnStartScreen;
        instance.showDocumentationLinkInProfileMenu =
            data.showDocumentationLinkInProfileMenu;
        instance.showDocumentationLinkOnStartScreen =
            data.showDocumentationLinkOnStartScreen;
        instance.showSupportUrlOnStartScreen = data.showSupportUrlOnStartScreen;
        instance.supportUrl = data.supportUrl;
        return instance;
    }
}

export class ListOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.ListOutputStrategy';
    'propertyName': string;

    static 'fromData'(
        data: ListOutputStrategy,
        target?: ListOutputStrategy,
    ): ListOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new ListOutputStrategy();
        super.fromData(data, instance);
        instance.propertyName = data.propertyName;
        return instance;
    }
}

export class LocationConfig {
    attributionText: string;
    locationEnabled: boolean;
    mapLayerType: MapLayerType;
    tileServerUrl: string;

    static fromData(
        data: LocationConfig,
        target?: LocationConfig,
    ): LocationConfig {
        if (!data) {
            return data;
        }
        const instance = target || new LocationConfig();
        instance.attributionText = data.attributionText;
        instance.locationEnabled = data.locationEnabled;
        instance.mapLayerType = data.mapLayerType;
        instance.tileServerUrl = data.tileServerUrl;
        return instance;
    }
}

export class MappingProperty extends StaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.MappingProperty'
        | 'org.apache.streampipes.model.staticproperty.MappingPropertyUnary'
        | 'org.apache.streampipes.model.staticproperty.MappingPropertyNary';
    'mapsFromOptions': string[];
    'propertyScope': string;
    'requirementSelector': string;

    static 'fromData'(
        data: MappingProperty,
        target?: MappingProperty,
    ): MappingProperty {
        if (!data) {
            return data;
        }
        const instance = target || new MappingProperty();
        super.fromData(data, instance);
        instance.mapsFromOptions = __getCopyArrayFn(__identity<string>())(
            data.mapsFromOptions,
        );
        instance.propertyScope = data.propertyScope;
        instance.requirementSelector = data.requirementSelector;
        return instance;
    }

    static 'fromDataUnion'(data: MappingPropertyUnion): MappingPropertyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.staticproperty.MappingPropertyNary':
                return MappingPropertyNary.fromData(data);
            case 'org.apache.streampipes.model.staticproperty.MappingPropertyUnary':
                return MappingPropertyUnary.fromData(data);
        }
    }
}

export class MappingPropertyNary extends MappingProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.MappingPropertyNary';
    'selectedProperties': string[];

    static 'fromData'(
        data: MappingPropertyNary,
        target?: MappingPropertyNary,
    ): MappingPropertyNary {
        if (!data) {
            return data;
        }
        const instance = target || new MappingPropertyNary();
        super.fromData(data, instance);
        instance.selectedProperties = __getCopyArrayFn(__identity<string>())(
            data.selectedProperties,
        );
        return instance;
    }
}

export class MappingPropertyUnary extends MappingProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.MappingPropertyUnary';
    'selectedProperty': string;

    static 'fromData'(
        data: MappingPropertyUnary,
        target?: MappingPropertyUnary,
    ): MappingPropertyUnary {
        if (!data) {
            return data;
        }
        const instance = target || new MappingPropertyUnary();
        super.fromData(data, instance);
        instance.selectedProperty = data.selectedProperty;
        return instance;
    }
}

export class MatchingStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.MatchingStaticProperty';
    'matchLeft': string;
    'matchRight': string;

    static 'fromData'(
        data: MatchingStaticProperty,
        target?: MatchingStaticProperty,
    ): MatchingStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new MatchingStaticProperty();
        super.fromData(data, instance);
        instance.matchLeft = data.matchLeft;
        instance.matchRight = data.matchRight;
        return instance;
    }
}

export class MeasurementUpdateInfo {
    chartSchemaUpdateInfos: ChartSchemaUpdateInfo[];
    criticalMeasurementFieldChanges: CriticalMeasurementFieldChange[];
    measurementName: string;

    static fromData(
        data: MeasurementUpdateInfo,
        target?: MeasurementUpdateInfo,
    ): MeasurementUpdateInfo {
        if (!data) {
            return data;
        }
        const instance = target || new MeasurementUpdateInfo();
        instance.chartSchemaUpdateInfos = __getCopyArrayFn(
            ChartSchemaUpdateInfo.fromData,
        )(data.chartSchemaUpdateInfos);
        instance.criticalMeasurementFieldChanges = __getCopyArrayFn(
            CriticalMeasurementFieldChange.fromData,
        )(data.criticalMeasurementFieldChanges);
        instance.measurementName = data.measurementName;
        return instance;
    }
}

export class MessageCounter {
    counter: number;
    lastTimestamp: number;
    size: number;

    static fromData(
        data: MessageCounter,
        target?: MessageCounter,
    ): MessageCounter {
        if (!data) {
            return data;
        }
        const instance = target || new MessageCounter();
        instance.counter = data.counter;
        instance.lastTimestamp = data.lastTimestamp;
        instance.size = data.size;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class MoveRuleDescription extends SchemaTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.schema.MoveRuleDescription';
    'newRuntimeKey': string;
    'oldRuntimeKey': string;

    static 'fromData'(
        data: MoveRuleDescription,
        target?: MoveRuleDescription,
    ): MoveRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new MoveRuleDescription();
        super.fromData(data, instance);
        instance.newRuntimeKey = data.newRuntimeKey;
        instance.oldRuntimeKey = data.oldRuntimeKey;
        return instance;
    }
}

export class MqttTransportProtocol extends TransportProtocol {
    '@class': 'org.apache.streampipes.model.grounding.MqttTransportProtocol';
    'port': number;

    static 'fromData'(
        data: MqttTransportProtocol,
        target?: MqttTransportProtocol,
    ): MqttTransportProtocol {
        if (!data) {
            return data;
        }
        const instance = target || new MqttTransportProtocol();
        super.fromData(data, instance);
        instance.port = data.port;
        return instance;
    }
}

export class NatsTransportProtocol extends TransportProtocol {
    '@class': 'org.apache.streampipes.model.grounding.NatsTransportProtocol';
    'port': number;
    'token': string;

    static 'fromData'(
        data: NatsTransportProtocol,
        target?: NatsTransportProtocol,
    ): NatsTransportProtocol {
        if (!data) {
            return data;
        }
        const instance = target || new NatsTransportProtocol();
        super.fromData(data, instance);
        instance.port = data.port;
        instance.token = data.token;
        return instance;
    }
}

export class Notification {
    additionalInformation: string;
    description: string;
    title: string;

    static fromData(data: Notification, target?: Notification): Notification {
        if (!data) {
            return data;
        }
        const instance = target || new Notification();
        instance.additionalInformation = data.additionalInformation;
        instance.description = data.description;
        instance.title = data.title;
        return instance;
    }
}

export class OneOfStaticProperty extends SelectionStaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.OneOfStaticProperty'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty';

    static 'fromData'(
        data: OneOfStaticProperty,
        target?: OneOfStaticProperty,
    ): OneOfStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new OneOfStaticProperty();
        super.fromData(data, instance);
        return instance;
    }

    static 'fromDataUnion'(
        data: OneOfStaticPropertyUnion,
    ): OneOfStaticPropertyUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty':
                return RuntimeResolvableOneOfStaticProperty.fromData(data);
        }
    }
}

export class Option {
    elementId: string;
    internalName: string;
    name: string;
    selected: boolean;

    static fromData(data: Option, target?: Option): Option {
        if (!data) {
            return data;
        }
        const instance = target || new Option();
        instance.elementId = data.elementId;
        instance.internalName = data.internalName;
        instance.name = data.name;
        instance.selected = data.selected;
        return instance;
    }
}

export class OutputConfiguration {
    keep: string[];
    userDefined: UserDefinedOutput[];

    static fromData(
        data: OutputConfiguration,
        target?: OutputConfiguration,
    ): OutputConfiguration {
        if (!data) {
            return data;
        }
        const instance = target || new OutputConfiguration();
        instance.keep = __getCopyArrayFn(__identity<string>())(data.keep);
        instance.userDefined = __getCopyArrayFn(UserDefinedOutput.fromData)(
            data.userDefined,
        );
        return instance;
    }
}

export interface PersistPipelineOwner {
    elementId: string;
    persistPipelineIds: string[];
}

export class Pipeline implements Storable {
    _id: string;
    _rev: string;
    actions: DataSinkInvocation[];
    createdAt: number;
    createdByUser: string;
    description: string;
    elementId: string;
    healthStatus: PipelineHealthStatus;
    labels: string[];
    lastMigratedAt: number;
    managedBy: string;
    name: string;
    pipelineNotifications: string[];
    publicElement: boolean;
    restartOnSystemReboot: boolean;
    rev: string;
    running: boolean;
    sepas: DataProcessorInvocation[];
    startedAt: number;
    streams: SpDataStream[];
    valid: boolean;

    static fromData(data: Pipeline, target?: Pipeline): Pipeline {
        if (!data) {
            return data;
        }
        const instance = target || new Pipeline();
        instance._id = data._id;
        instance._rev = data._rev;
        instance.actions = __getCopyArrayFn(DataSinkInvocation.fromData)(
            data.actions,
        );
        instance.createdAt = data.createdAt;
        instance.createdByUser = data.createdByUser;
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.healthStatus = data.healthStatus;
        instance.labels = __getCopyArrayFn(__identity<string>())(data.labels);
        instance.lastMigratedAt = data.lastMigratedAt;
        instance.managedBy = data.managedBy;
        instance.name = data.name;
        instance.pipelineNotifications = __getCopyArrayFn(__identity<string>())(
            data.pipelineNotifications,
        );
        instance.publicElement = data.publicElement;
        instance.restartOnSystemReboot = data.restartOnSystemReboot;
        instance.rev = data.rev;
        instance.running = data.running;
        instance.sepas = __getCopyArrayFn(DataProcessorInvocation.fromData)(
            data.sepas,
        );
        instance.startedAt = data.startedAt;
        instance.streams = __getCopyArrayFn(SpDataStream.fromData)(
            data.streams,
        );
        instance.valid = data.valid;
        return instance;
    }
}

export class PipelineCanvasComment {
    comment: string;
    position: CanvasPosition;

    static fromData(
        data: PipelineCanvasComment,
        target?: PipelineCanvasComment,
    ): PipelineCanvasComment {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineCanvasComment();
        instance.comment = data.comment;
        instance.position = CanvasPosition.fromData(data.position);
        return instance;
    }
}

export class PipelineCanvasMetadata {
    _id: string;
    _rev: string;
    comments: PipelineCanvasComment[];
    pipelineElementMetadata: { [index: string]: PipelineElementMetadata };
    pipelineId: string;

    static fromData(
        data: PipelineCanvasMetadata,
        target?: PipelineCanvasMetadata,
    ): PipelineCanvasMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineCanvasMetadata();
        instance._id = data._id;
        instance._rev = data._rev;
        instance.comments = __getCopyArrayFn(PipelineCanvasComment.fromData)(
            data.comments,
        );
        instance.pipelineElementMetadata = __getCopyObjectFn(
            PipelineElementMetadata.fromData,
        )(data.pipelineElementMetadata);
        instance.pipelineId = data.pipelineId;
        return instance;
    }
}

export class PipelineEdgeValidation {
    sourceId: string;
    status: EdgeValidationStatus;
    targetId: string;

    static fromData(
        data: PipelineEdgeValidation,
        target?: PipelineEdgeValidation,
    ): PipelineEdgeValidation {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineEdgeValidation();
        instance.sourceId = data.sourceId;
        instance.status = EdgeValidationStatus.fromData(data.status);
        instance.targetId = data.targetId;
        return instance;
    }
}

export class PipelineElementMetadata {
    customName: string;
    position: CanvasPosition;

    static fromData(
        data: PipelineElementMetadata,
        target?: PipelineElementMetadata,
    ): PipelineElementMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementMetadata();
        instance.customName = data.customName;
        instance.position = CanvasPosition.fromData(data.position);
        return instance;
    }
}

export class PipelineElementMonitoringInfo {
    consumedMessageInfoExists: boolean;
    consumedMessagesInfos: ConsumedMessagesInfo[];
    pipelineElementId: string;
    pipelineElementName: string;
    producedMessageInfoExists: boolean;
    producedMessagesInfo: ProducedMessagesInfo;

    static fromData(
        data: PipelineElementMonitoringInfo,
        target?: PipelineElementMonitoringInfo,
    ): PipelineElementMonitoringInfo {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementMonitoringInfo();
        instance.consumedMessageInfoExists = data.consumedMessageInfoExists;
        instance.consumedMessagesInfos = __getCopyArrayFn(
            ConsumedMessagesInfo.fromData,
        )(data.consumedMessagesInfos);
        instance.pipelineElementId = data.pipelineElementId;
        instance.pipelineElementName = data.pipelineElementName;
        instance.producedMessageInfoExists = data.producedMessageInfoExists;
        instance.producedMessagesInfo = ProducedMessagesInfo.fromData(
            data.producedMessagesInfo,
        );
        return instance;
    }
}

export class PipelineElementRecommendation {
    description: string;
    elementId: string;
    name: string;

    static fromData(
        data: PipelineElementRecommendation,
        target?: PipelineElementRecommendation,
    ): PipelineElementRecommendation {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementRecommendation();
        instance.description = data.description;
        instance.elementId = data.elementId;
        instance.name = data.name;
        return instance;
    }
}

export class PipelineElementRecommendationMessage {
    possibleElements: PipelineElementRecommendation[];
    success: boolean;

    static fromData(
        data: PipelineElementRecommendationMessage,
        target?: PipelineElementRecommendationMessage,
    ): PipelineElementRecommendationMessage {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementRecommendationMessage();
        instance.possibleElements = __getCopyArrayFn(
            PipelineElementRecommendation.fromData,
        )(data.possibleElements);
        instance.success = data.success;
        return instance;
    }
}

export class PipelineElementStatus {
    elementId: string;
    elementName: string;
    optionalMessage: string;
    success: boolean;

    static fromData(
        data: PipelineElementStatus,
        target?: PipelineElementStatus,
    ): PipelineElementStatus {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementStatus();
        instance.elementId = data.elementId;
        instance.elementName = data.elementName;
        instance.optionalMessage = data.optionalMessage;
        instance.success = data.success;
        return instance;
    }
}

export class PipelineElementTemplate implements Storable {
    basePipelineElementAppId: string;
    couchDbId: string;
    couchDbRev: string;
    elementId: string;
    rev: string;
    templateConfigs: { [index: string]: any }[];
    templateDescription: string;
    templateName: string;

    static fromData(
        data: PipelineElementTemplate,
        target?: PipelineElementTemplate,
    ): PipelineElementTemplate {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementTemplate();
        instance.basePipelineElementAppId = data.basePipelineElementAppId;
        instance.couchDbId = data.couchDbId;
        instance.couchDbRev = data.couchDbRev;
        instance.elementId = data.elementId;
        instance.rev = data.rev;
        instance.templateConfigs = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.templateConfigs);
        instance.templateDescription = data.templateDescription;
        instance.templateName = data.templateName;
        return instance;
    }
}

export class PipelineElementValidationInfo {
    level: ValidationInfoLevel;
    message: string;

    static fromData(
        data: PipelineElementValidationInfo,
        target?: PipelineElementValidationInfo,
    ): PipelineElementValidationInfo {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineElementValidationInfo();
        instance.level = data.level;
        instance.message = data.message;
        return instance;
    }
}

export class PipelineModification {
    domId: string;
    elementId: string;
    inputStreams: SpDataStream[];
    outputStrategies: OutputStrategyUnion[];
    outputStream: SpDataStream;
    pipelineElementValid: boolean;
    staticProperties: StaticPropertyUnion[];
    validationInfos: PipelineElementValidationInfo[];

    static fromData(
        data: PipelineModification,
        target?: PipelineModification,
    ): PipelineModification {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineModification();
        instance.domId = data.domId;
        instance.elementId = data.elementId;
        instance.inputStreams = __getCopyArrayFn(SpDataStream.fromData)(
            data.inputStreams,
        );
        instance.outputStrategies = __getCopyArrayFn(
            OutputStrategy.fromDataUnion,
        )(data.outputStrategies);
        instance.outputStream = SpDataStream.fromData(data.outputStream);
        instance.pipelineElementValid = data.pipelineElementValid;
        instance.staticProperties = __getCopyArrayFn(
            StaticProperty.fromDataUnion,
        )(data.staticProperties);
        instance.validationInfos = __getCopyArrayFn(
            PipelineElementValidationInfo.fromData,
        )(data.validationInfos);
        return instance;
    }
}

export class PipelineModificationMessage extends Message {
    edgeValidations: PipelineEdgeValidation[];
    pipelineModifications: PipelineModification[];
    pipelineValid: boolean;

    static fromData(
        data: PipelineModificationMessage,
        target?: PipelineModificationMessage,
    ): PipelineModificationMessage {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineModificationMessage();
        super.fromData(data, instance);
        instance.edgeValidations = __getCopyArrayFn(
            PipelineEdgeValidation.fromData,
        )(data.edgeValidations);
        instance.pipelineModifications = __getCopyArrayFn(
            PipelineModification.fromData,
        )(data.pipelineModifications);
        instance.pipelineValid = data.pipelineValid;
        return instance;
    }
}

export class PipelineMonitoringInfo {
    createdAt: number;
    pipelineElementMonitoringInfo: PipelineElementMonitoringInfo[];
    pipelineId: string;
    startedAt: number;

    static fromData(
        data: PipelineMonitoringInfo,
        target?: PipelineMonitoringInfo,
    ): PipelineMonitoringInfo {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineMonitoringInfo();
        instance.createdAt = data.createdAt;
        instance.pipelineElementMonitoringInfo = __getCopyArrayFn(
            PipelineElementMonitoringInfo.fromData,
        )(data.pipelineElementMonitoringInfo);
        instance.pipelineId = data.pipelineId;
        instance.startedAt = data.startedAt;
        return instance;
    }
}

export class PipelineOperationStatus {
    elementStatus: PipelineElementStatus[];
    pipelineId: string;
    pipelineName: string;
    success: boolean;
    title: string;

    static fromData(
        data: PipelineOperationStatus,
        target?: PipelineOperationStatus,
    ): PipelineOperationStatus {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineOperationStatus();
        instance.elementStatus = __getCopyArrayFn(
            PipelineElementStatus.fromData,
        )(data.elementStatus);
        instance.pipelineId = data.pipelineId;
        instance.pipelineName = data.pipelineName;
        instance.success = data.success;
        instance.title = data.title;
        return instance;
    }
}

export class PipelinePlaceholderConfig {
    id: string;
    ref: string;

    static fromData(
        data: PipelinePlaceholderConfig,
        target?: PipelinePlaceholderConfig,
    ): PipelinePlaceholderConfig {
        if (!data) {
            return data;
        }
        const instance = target || new PipelinePlaceholderConfig();
        instance.id = data.id;
        instance.ref = data.ref;
        return instance;
    }
}

export class PipelinePlaceholders {
    requiredConfigs: PipelinePlaceholderConfig[];
    requiredStreamInputs: string[];

    static fromData(
        data: PipelinePlaceholders,
        target?: PipelinePlaceholders,
    ): PipelinePlaceholders {
        if (!data) {
            return data;
        }
        const instance = target || new PipelinePlaceholders();
        instance.requiredConfigs = __getCopyArrayFn(
            PipelinePlaceholderConfig.fromData,
        )(data.requiredConfigs);
        instance.requiredStreamInputs = __getCopyArrayFn(__identity<string>())(
            data.requiredStreamInputs,
        );
        return instance;
    }
}

export class PipelinePreviewModel {
    elementErrors: { [index: string]: string };
    elementIdMappings: { [index: string]: string };
    maxDurationMillis: number;
    previewId: string;

    static fromData(
        data: PipelinePreviewModel,
        target?: PipelinePreviewModel,
    ): PipelinePreviewModel {
        if (!data) {
            return data;
        }
        const instance = target || new PipelinePreviewModel();
        instance.elementErrors = __getCopyObjectFn(__identity<string>())(
            data.elementErrors,
        );
        instance.elementIdMappings = __getCopyObjectFn(__identity<string>())(
            data.elementIdMappings,
        );
        instance.maxDurationMillis = data.maxDurationMillis;
        instance.previewId = data.previewId;
        return instance;
    }
}

export class PipelineStatusMessage {
    message: string;
    messageType: string;
    pipelineId: string;
    timestamp: number;

    static fromData(
        data: PipelineStatusMessage,
        target?: PipelineStatusMessage,
    ): PipelineStatusMessage {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineStatusMessage();
        instance.message = data.message;
        instance.messageType = data.messageType;
        instance.pipelineId = data.pipelineId;
        instance.timestamp = data.timestamp;
        return instance;
    }
}

export class PipelineTemplateGenerationRequest {
    pipelineDescription: string;
    pipelineName: string;
    streams: { [index: string]: string };
    template: CompactPipelineTemplate;

    static fromData(
        data: PipelineTemplateGenerationRequest,
        target?: PipelineTemplateGenerationRequest,
    ): PipelineTemplateGenerationRequest {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineTemplateGenerationRequest();
        instance.pipelineDescription = data.pipelineDescription;
        instance.pipelineName = data.pipelineName;
        instance.streams = __getCopyObjectFn(__identity<string>())(
            data.streams,
        );
        instance.template = CompactPipelineTemplate.fromData(data.template);
        return instance;
    }
}

export class PipelineUpdateInfo {
    canAutoMigrate: boolean;
    chartSchemaUpdateInfos: ChartSchemaUpdateInfo[];
    migrationInfo: string;
    pipelineId: string;
    pipelineName: string;
    validationInfos: { [index: string]: PipelineElementValidationInfo[] };
    validationUnavailable: boolean;

    static fromData(
        data: PipelineUpdateInfo,
        target?: PipelineUpdateInfo,
    ): PipelineUpdateInfo {
        if (!data) {
            return data;
        }
        const instance = target || new PipelineUpdateInfo();
        instance.canAutoMigrate = data.canAutoMigrate;
        instance.chartSchemaUpdateInfos = __getCopyArrayFn(
            ChartSchemaUpdateInfo.fromData,
        )(data.chartSchemaUpdateInfos);
        instance.migrationInfo = data.migrationInfo;
        instance.pipelineId = data.pipelineId;
        instance.pipelineName = data.pipelineName;
        instance.validationInfos = __getCopyObjectFn(
            __getCopyArrayFn(PipelineElementValidationInfo.fromData),
        )(data.validationInfos);
        instance.validationUnavailable = data.validationUnavailable;
        return instance;
    }
}

export class ProducedMessagesInfo extends MessagesInfo {
    totalProducedMessages: number;
    totalProducedMessagesSincePipelineStart: number;

    static fromData(
        data: ProducedMessagesInfo,
        target?: ProducedMessagesInfo,
    ): ProducedMessagesInfo {
        if (!data) {
            return data;
        }
        const instance = target || new ProducedMessagesInfo();
        super.fromData(data, instance);
        instance.totalProducedMessages = data.totalProducedMessages;
        instance.totalProducedMessagesSincePipelineStart =
            data.totalProducedMessagesSincePipelineStart;
        return instance;
    }
}

export class PropertyRenameRule {
    newRuntimeName: string;
    runtimeId: string;

    static fromData(
        data: PropertyRenameRule,
        target?: PropertyRenameRule,
    ): PropertyRenameRule {
        if (!data) {
            return data;
        }
        const instance = target || new PropertyRenameRule();
        instance.newRuntimeName = data.newRuntimeName;
        instance.runtimeId = data.runtimeId;
        return instance;
    }
}

export class PropertyValueSpecification {
    maxValue: number;
    minValue: number;
    step: number;

    static fromData(
        data: PropertyValueSpecification,
        target?: PropertyValueSpecification,
    ): PropertyValueSpecification {
        if (!data) {
            return data;
        }
        const instance = target || new PropertyValueSpecification();
        instance.maxValue = data.maxValue;
        instance.minValue = data.minValue;
        instance.step = data.step;
        return instance;
    }
}

export class PulsarTransportProtocol extends TransportProtocol {
    '@class': 'org.apache.streampipes.model.grounding.PulsarTransportProtocol';

    static 'fromData'(
        data: PulsarTransportProtocol,
        target?: PulsarTransportProtocol,
    ): PulsarTransportProtocol {
        if (!data) {
            return data;
        }
        const instance = target || new PulsarTransportProtocol();
        super.fromData(data, instance);
        return instance;
    }
}

export class QuantitativeValue extends ValueSpecification {
    '@class': 'org.apache.streampipes.model.schema.QuantitativeValue';
    'maxValue': number;
    'minValue': number;
    'step': number;

    static 'fromData'(
        data: QuantitativeValue,
        target?: QuantitativeValue,
    ): QuantitativeValue {
        if (!data) {
            return data;
        }
        const instance = target || new QuantitativeValue();
        super.fromData(data, instance);
        instance.maxValue = data.maxValue;
        instance.minValue = data.minValue;
        instance.step = data.step;
        return instance;
    }
}

export class ReduceEventRateRule {
    aggregationTimeWindow: number;
    aggregationType: string;

    static fromData(
        data: ReduceEventRateRule,
        target?: ReduceEventRateRule,
    ): ReduceEventRateRule {
        if (!data) {
            return data;
        }
        const instance = target || new ReduceEventRateRule();
        instance.aggregationTimeWindow = data.aggregationTimeWindow;
        instance.aggregationType = data.aggregationType;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class RegexTransformationRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.RegexTransformationRuleDescription';
    'regex': string;
    'replaceAll': boolean;
    'replaceWith': string;
    'runtimeKey': string;

    static 'fromData'(
        data: RegexTransformationRuleDescription,
        target?: RegexTransformationRuleDescription,
    ): RegexTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new RegexTransformationRuleDescription();
        super.fromData(data, instance);
        instance.regex = data.regex;
        instance.replaceAll = data.replaceAll;
        instance.replaceWith = data.replaceWith;
        instance.runtimeKey = data.runtimeKey;
        return instance;
    }
}

export class RemoveDuplicateRule {
    filterTimeWindow: string;

    static fromData(
        data: RemoveDuplicateRule,
        target?: RemoveDuplicateRule,
    ): RemoveDuplicateRule {
        if (!data) {
            return data;
        }
        const instance = target || new RemoveDuplicateRule();
        instance.filterTimeWindow = data.filterTimeWindow;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class RemoveDuplicatesTransformationRuleDescription extends StreamTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.stream.RemoveDuplicatesTransformationRuleDescription';
    'filterTimeWindow': string;

    static 'fromData'(
        data: RemoveDuplicatesTransformationRuleDescription,
        target?: RemoveDuplicatesTransformationRuleDescription,
    ): RemoveDuplicatesTransformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance =
            target || new RemoveDuplicatesTransformationRuleDescription();
        super.fromData(data, instance);
        instance.filterTimeWindow = data.filterTimeWindow;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class RenameRuleDescription extends SchemaTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.schema.RenameRuleDescription';
    'newRuntimeKey': string;
    'oldRuntimeKey': string;

    static 'fromData'(
        data: RenameRuleDescription,
        target?: RenameRuleDescription,
    ): RenameRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new RenameRuleDescription();
        super.fromData(data, instance);
        instance.newRuntimeKey = data.newRuntimeKey;
        instance.oldRuntimeKey = data.oldRuntimeKey;
        return instance;
    }
}

export class ResourceMetadata {
    createdAtEpochMs: number;
    lastModifiedEpochMs: number;

    static fromData(
        data: ResourceMetadata,
        target?: ResourceMetadata,
    ): ResourceMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new ResourceMetadata();
        instance.createdAtEpochMs = data.createdAtEpochMs;
        instance.lastModifiedEpochMs = data.lastModifiedEpochMs;
        return instance;
    }
}

export class RetentionExportConfig {
    exportConfig: ExportConfig;
    exportProviderId: string;
    lastExport: string;
    retentionLog: RetentionLog[];

    static fromData(
        data: RetentionExportConfig,
        target?: RetentionExportConfig,
    ): RetentionExportConfig {
        if (!data) {
            return data;
        }
        const instance = target || new RetentionExportConfig();
        instance.exportConfig = ExportConfig.fromData(data.exportConfig);
        instance.exportProviderId = data.exportProviderId;
        instance.lastExport = data.lastExport;
        instance.retentionLog = __getCopyArrayFn(RetentionLog.fromData)(
            data.retentionLog,
        );
        return instance;
    }
}

export class RetentionLog {
    date: string;
    error: string;
    name: string;
    status: boolean;

    static fromData(data: RetentionLog, target?: RetentionLog): RetentionLog {
        if (!data) {
            return data;
        }
        const instance = target || new RetentionLog();
        instance.date = data.date;
        instance.error = data.error;
        instance.name = data.name;
        instance.status = data.status;
        return instance;
    }
}

export class RetentionTimeConfig {
    dataRetentionConfig: DataRetentionConfig;
    retentionExportConfig: RetentionExportConfig;

    static fromData(
        data: RetentionTimeConfig,
        target?: RetentionTimeConfig,
    ): RetentionTimeConfig {
        if (!data) {
            return data;
        }
        const instance = target || new RetentionTimeConfig();
        instance.dataRetentionConfig = DataRetentionConfig.fromData(
            data.dataRetentionConfig,
        );
        instance.retentionExportConfig = RetentionExportConfig.fromData(
            data.retentionExportConfig,
        );
        return instance;
    }
}

export class RuntimeOptionsRequest {
    '@class':
        | 'org.apache.streampipes.model.runtime.RuntimeOptionsRequest'
        | 'org.apache.streampipes.model.runtime.RuntimeOptionsResponse';
    'appId': string;
    'belongsTo': string;
    'deploymentConfiguration': ExtensionDeploymentConfiguration;
    'inputStreams': SpDataStream[];
    'requestId': string;
    'staticProperties': StaticPropertyUnion[];

    static 'fromData'(
        data: RuntimeOptionsRequest,
        target?: RuntimeOptionsRequest,
    ): RuntimeOptionsRequest {
        if (!data) {
            return data;
        }
        const instance = target || new RuntimeOptionsRequest();
        instance['@class'] = data['@class'];
        instance.appId = data.appId;
        instance.belongsTo = data.belongsTo;
        instance.deploymentConfiguration =
            ExtensionDeploymentConfiguration.fromData(
                data.deploymentConfiguration,
            );
        instance.inputStreams = __getCopyArrayFn(SpDataStream.fromData)(
            data.inputStreams,
        );
        instance.requestId = data.requestId;
        instance.staticProperties = __getCopyArrayFn(
            StaticProperty.fromDataUnion,
        )(data.staticProperties);
        return instance;
    }
}

export class RuntimeOptionsResponse extends RuntimeOptionsRequest {
    '@class': 'org.apache.streampipes.model.runtime.RuntimeOptionsResponse';
    'staticProperty': StaticPropertyUnion;

    static 'fromData'(
        data: RuntimeOptionsResponse,
        target?: RuntimeOptionsResponse,
    ): RuntimeOptionsResponse {
        if (!data) {
            return data;
        }
        const instance = target || new RuntimeOptionsResponse();
        super.fromData(data, instance);
        instance.staticProperty = StaticProperty.fromDataUnion(
            data.staticProperty,
        );
        return instance;
    }
}

export class RuntimeResolvableAnyStaticProperty extends AnyStaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty';
    'dependsOn': string[];

    static 'fromData'(
        data: RuntimeResolvableAnyStaticProperty,
        target?: RuntimeResolvableAnyStaticProperty,
    ): RuntimeResolvableAnyStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new RuntimeResolvableAnyStaticProperty();
        super.fromData(data, instance);
        instance.dependsOn = __getCopyArrayFn(__identity<string>())(
            data.dependsOn,
        );
        return instance;
    }
}

export class StaticPropertyGroup extends StaticProperty {
    '@class':
        | 'org.apache.streampipes.model.staticproperty.StaticPropertyGroup'
        | 'org.apache.streampipes.model.staticproperty.RuntimeResolvableGroupStaticProperty';
    'horizontalRendering': boolean;
    'showLabel': boolean;
    'staticProperties': StaticPropertyUnion[];

    static 'fromData'(
        data: StaticPropertyGroup,
        target?: StaticPropertyGroup,
    ): StaticPropertyGroup {
        if (!data) {
            return data;
        }
        const instance = target || new StaticPropertyGroup();
        super.fromData(data, instance);
        instance.horizontalRendering = data.horizontalRendering;
        instance.showLabel = data.showLabel;
        instance.staticProperties = __getCopyArrayFn(
            StaticProperty.fromDataUnion,
        )(data.staticProperties);
        return instance;
    }
}

export class RuntimeResolvableGroupStaticProperty extends StaticPropertyGroup {
    '@class': 'org.apache.streampipes.model.staticproperty.RuntimeResolvableGroupStaticProperty';
    'dependsOn': string[];

    static 'fromData'(
        data: RuntimeResolvableGroupStaticProperty,
        target?: RuntimeResolvableGroupStaticProperty,
    ): RuntimeResolvableGroupStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new RuntimeResolvableGroupStaticProperty();
        super.fromData(data, instance);
        instance.dependsOn = __getCopyArrayFn(__identity<string>())(
            data.dependsOn,
        );
        return instance;
    }
}

export class RuntimeResolvableOneOfStaticProperty extends OneOfStaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty';
    'dependsOn': string[];

    static 'fromData'(
        data: RuntimeResolvableOneOfStaticProperty,
        target?: RuntimeResolvableOneOfStaticProperty,
    ): RuntimeResolvableOneOfStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new RuntimeResolvableOneOfStaticProperty();
        super.fromData(data, instance);
        instance.dependsOn = __getCopyArrayFn(__identity<string>())(
            data.dependsOn,
        );
        return instance;
    }
}

export class RuntimeResolvableTreeInputStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.RuntimeResolvableTreeInputStaticProperty';
    'dependsOn': string[];
    'latestFetchedNodes': TreeInputNode[];
    'multiSelection': boolean;
    'nextBaseNodeToResolve': string;
    'nodes': TreeInputNode[];
    'resolveDynamically': boolean;
    'selectedNodesInternalNames': string[];

    static 'fromData'(
        data: RuntimeResolvableTreeInputStaticProperty,
        target?: RuntimeResolvableTreeInputStaticProperty,
    ): RuntimeResolvableTreeInputStaticProperty {
        if (!data) {
            return data;
        }
        const instance =
            target || new RuntimeResolvableTreeInputStaticProperty();
        super.fromData(data, instance);
        instance.dependsOn = __getCopyArrayFn(__identity<string>())(
            data.dependsOn,
        );
        instance.latestFetchedNodes = __getCopyArrayFn(TreeInputNode.fromData)(
            data.latestFetchedNodes,
        );
        instance.multiSelection = data.multiSelection;
        instance.nextBaseNodeToResolve = data.nextBaseNodeToResolve;
        instance.nodes = __getCopyArrayFn(TreeInputNode.fromData)(data.nodes);
        instance.resolveDynamically = data.resolveDynamically;
        instance.selectedNodesInternalNames = __getCopyArrayFn(
            __identity<string>(),
        )(data.selectedNodesInternalNames);
        return instance;
    }
}

export class SampleData {
    fieldStatusInfos: { [index: string]: FieldStatusInfo };
    samples: { [index: string]: any }[];

    static fromData(data: SampleData, target?: SampleData): SampleData {
        if (!data) {
            return data;
        }
        const instance = target || new SampleData();
        instance.fieldStatusInfos = __getCopyObjectFn(FieldStatusInfo.fromData)(
            data.fieldStatusInfos,
        );
        instance.samples = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.samples);
        return instance;
    }
}

export class ScriptMetadata {
    language: string;
    name: string;
    template: string;

    static fromData(
        data: ScriptMetadata,
        target?: ScriptMetadata,
    ): ScriptMetadata {
        if (!data) {
            return data;
        }
        const instance = target || new ScriptMetadata();
        instance.language = data.language;
        instance.name = data.name;
        instance.template = data.template;
        return instance;
    }
}

export class SecretStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.SecretStaticProperty';
    'encrypted': boolean;
    'value': string;

    static 'fromData'(
        data: SecretStaticProperty,
        target?: SecretStaticProperty,
    ): SecretStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new SecretStaticProperty();
        super.fromData(data, instance);
        instance.encrypted = data.encrypted;
        instance.value = data.value;
        return instance;
    }
}

export class ShortUserInfo {
    displayName: string;
    email: string;
    principalId: string;
    principalType: string;

    static fromData(
        data: ShortUserInfo,
        target?: ShortUserInfo,
    ): ShortUserInfo {
        if (!data) {
            return data;
        }
        const instance = target || new ShortUserInfo();
        instance.displayName = data.displayName;
        instance.email = data.email;
        instance.principalId = data.principalId;
        instance.principalType = data.principalType;
        return instance;
    }
}

export class TopicDefinition {
    '@class':
        | 'org.apache.streampipes.model.grounding.SimpleTopicDefinition'
        | 'org.apache.streampipes.model.grounding.WildcardTopicDefinition';
    'actualTopicName': string;

    static 'fromData'(
        data: TopicDefinition,
        target?: TopicDefinition,
    ): TopicDefinition {
        if (!data) {
            return data;
        }
        const instance = target || new TopicDefinition();
        instance['@class'] = data['@class'];
        instance.actualTopicName = data.actualTopicName;
        return instance;
    }

    static 'fromDataUnion'(data: TopicDefinitionUnion): TopicDefinitionUnion {
        if (!data) {
            return data;
        }
        switch (data['@class']) {
            case 'org.apache.streampipes.model.grounding.SimpleTopicDefinition':
                return SimpleTopicDefinition.fromData(data);
            case 'org.apache.streampipes.model.grounding.WildcardTopicDefinition':
                return WildcardTopicDefinition.fromData(data);
        }
    }
}

export class SimpleTopicDefinition extends TopicDefinition {
    '@class': 'org.apache.streampipes.model.grounding.SimpleTopicDefinition';

    static 'fromData'(
        data: SimpleTopicDefinition,
        target?: SimpleTopicDefinition,
    ): SimpleTopicDefinition {
        if (!data) {
            return data;
        }
        const instance = target || new SimpleTopicDefinition();
        super.fromData(data, instance);
        return instance;
    }
}

export class SlideToggleStaticProperty extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty';
    'defaultValue': boolean;
    'selected': boolean;

    static 'fromData'(
        data: SlideToggleStaticProperty,
        target?: SlideToggleStaticProperty,
    ): SlideToggleStaticProperty {
        if (!data) {
            return data;
        }
        const instance = target || new SlideToggleStaticProperty();
        super.fromData(data, instance);
        instance.defaultValue = data.defaultValue;
        instance.selected = data.selected;
        return instance;
    }
}

export class SpAsset {
    additionalData: { [index: string]: any };
    assetDescription: string;
    assetId: string;
    assetLinks: AssetLink[];
    assetName: string;
    assetSite: AssetSite;
    assetType: AssetType;
    assets: SpAsset[];
    imageId: string;
    labelIds: string[];

    static fromData(data: SpAsset, target?: SpAsset): SpAsset {
        if (!data) {
            return data;
        }
        const instance = target || new SpAsset();
        instance.additionalData = __getCopyObjectFn(__identity<any>())(
            data.additionalData,
        );
        instance.assetDescription = data.assetDescription;
        instance.assetId = data.assetId;
        instance.assetLinks = __getCopyArrayFn(AssetLink.fromData)(
            data.assetLinks,
        );
        instance.assetName = data.assetName;
        instance.assetSite = AssetSite.fromData(data.assetSite);
        instance.assetType = AssetType.fromData(data.assetType);
        instance.assets = __getCopyArrayFn(SpAsset.fromData)(data.assets);
        instance.imageId = data.imageId;
        instance.labelIds = __getCopyArrayFn(__identity<string>())(
            data.labelIds,
        );
        return instance;
    }
}

export class SpAssetModel extends SpAsset implements Storable {
    appDocType: string;
    elementId: string;
    removable: boolean;
    rev: string;

    static fromData(data: SpAssetModel, target?: SpAssetModel): SpAssetModel {
        if (!data) {
            return data;
        }
        const instance = target || new SpAssetModel();
        super.fromData(data, instance);
        instance.appDocType = data.appDocType;
        instance.elementId = data.elementId;
        instance.removable = data.removable;
        instance.rev = data.rev;
        return instance;
    }
}

export class SpDataStream extends NamedStreamPipesEntity {
    '@class': 'org.apache.streampipes.model.SpDataStream';
    'category': string[];
    'correspondingAdapterId': string;
    'eventGrounding': EventGrounding;
    'eventSchema': EventSchema;
    'index': number;

    static 'fromData'(data: SpDataStream, target?: SpDataStream): SpDataStream {
        if (!data) {
            return data;
        }
        const instance = target || new SpDataStream();
        super.fromData(data, instance);
        instance.category = __getCopyArrayFn(__identity<string>())(
            data.category,
        );
        instance.correspondingAdapterId = data.correspondingAdapterId;
        instance.eventGrounding = EventGrounding.fromData(data.eventGrounding);
        instance.eventSchema = EventSchema.fromData(data.eventSchema);
        instance.index = data.index;
        return instance;
    }
}

export class SpLogEntry {
    errorMessage: SpLogMessage;
    timestamp: number;

    static fromData(data: SpLogEntry, target?: SpLogEntry): SpLogEntry {
        if (!data) {
            return data;
        }
        const instance = target || new SpLogEntry();
        instance.errorMessage = SpLogMessage.fromData(data.errorMessage);
        instance.timestamp = data.timestamp;
        return instance;
    }
}

export class SpLogMessage {
    cause: string;
    detail: string;
    fullStackTrace: string;
    level: SpLogLevel;
    title: string;

    static fromData(data: SpLogMessage, target?: SpLogMessage): SpLogMessage {
        if (!data) {
            return data;
        }
        const instance = target || new SpLogMessage();
        instance.cause = data.cause;
        instance.detail = data.detail;
        instance.fullStackTrace = data.fullStackTrace;
        instance.level = data.level;
        instance.title = data.title;
        return instance;
    }
}

export class SpMetricsEntry {
    lastTimestamp: number;
    messagesIn: { [index: string]: MessageCounter };
    messagesOut: MessageCounter;

    static fromData(
        data: SpMetricsEntry,
        target?: SpMetricsEntry,
    ): SpMetricsEntry {
        if (!data) {
            return data;
        }
        const instance = target || new SpMetricsEntry();
        instance.lastTimestamp = data.lastTimestamp;
        instance.messagesIn = __getCopyObjectFn(MessageCounter.fromData)(
            data.messagesIn,
        );
        instance.messagesOut = MessageCounter.fromData(data.messagesOut);
        return instance;
    }
}

export class SpQueryResult {
    allDataSeries: DataSeries[];
    forId: string;
    headers: string[];
    lastTimestamp: number;
    sourceIndex: number;
    spQueryStatus: SpQueryStatus;
    total: number;

    static fromData(
        data: SpQueryResult,
        target?: SpQueryResult,
    ): SpQueryResult {
        if (!data) {
            return data;
        }
        const instance = target || new SpQueryResult();
        instance.allDataSeries = __getCopyArrayFn(DataSeries.fromData)(
            data.allDataSeries,
        );
        instance.forId = data.forId;
        instance.headers = __getCopyArrayFn(__identity<string>())(data.headers);
        instance.lastTimestamp = data.lastTimestamp;
        instance.sourceIndex = data.sourceIndex;
        instance.spQueryStatus = data.spQueryStatus;
        instance.total = data.total;
        return instance;
    }
}

export interface SpResource {
    metadata: ResourceMetadata;
}

export class SpServiceConfiguration implements Storable {
    configs: ConfigItem[];
    elementId: string;
    rev: string;
    serviceGroup: string;
    serviceName: string;

    static fromData(
        data: SpServiceConfiguration,
        target?: SpServiceConfiguration,
    ): SpServiceConfiguration {
        if (!data) {
            return data;
        }
        const instance = target || new SpServiceConfiguration();
        instance.configs = __getCopyArrayFn(ConfigItem.fromData)(data.configs);
        instance.elementId = data.elementId;
        instance.rev = data.rev;
        instance.serviceGroup = data.serviceGroup;
        instance.serviceName = data.serviceName;
        return instance;
    }
}

export class SpServiceRegistration implements Storable {
    elementId: string;
    firstTimeSeenUnhealthy: number;
    healthCheckPath: string;
    host: string;
    labels: string[];
    port: number;
    providedExtensions: ExtensionItemDescription[];
    rev: string;
    scheme: string;
    status: SpServiceStatus;
    supportedScriptLanguages: ScriptMetadata[];
    svcGroup: string;
    svcId: string;
    svcType: string;
    tags: SpServiceTag[];
    weight: number;

    static fromData(
        data: SpServiceRegistration,
        target?: SpServiceRegistration,
    ): SpServiceRegistration {
        if (!data) {
            return data;
        }
        const instance = target || new SpServiceRegistration();
        instance.elementId = data.elementId;
        instance.firstTimeSeenUnhealthy = data.firstTimeSeenUnhealthy;
        instance.healthCheckPath = data.healthCheckPath;
        instance.host = data.host;
        instance.labels = __getCopyArrayFn(__identity<string>())(data.labels);
        instance.port = data.port;
        instance.providedExtensions = __getCopyArrayFn(
            ExtensionItemDescription.fromData,
        )(data.providedExtensions);
        instance.rev = data.rev;
        instance.scheme = data.scheme;
        instance.status = data.status;
        instance.supportedScriptLanguages = __getCopyArrayFn(
            ScriptMetadata.fromData,
        )(data.supportedScriptLanguages);
        instance.svcGroup = data.svcGroup;
        instance.svcId = data.svcId;
        instance.svcType = data.svcType;
        instance.tags = __getCopyArrayFn(SpServiceTag.fromData)(data.tags);
        instance.weight = data.weight;
        return instance;
    }
}

export class SpServiceTag {
    prefix: SpServiceTagPrefix;
    value: string;

    static fromData(data: SpServiceTag, target?: SpServiceTag): SpServiceTag {
        if (!data) {
            return data;
        }
        const instance = target || new SpServiceTag();
        instance.prefix = data.prefix;
        instance.value = data.value;
        return instance;
    }
}

export class StaticPropertyAlternative extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternative';
    'elementId': string;
    'selected': boolean;
    'staticProperty': StaticPropertyUnion;

    static 'fromData'(
        data: StaticPropertyAlternative,
        target?: StaticPropertyAlternative,
    ): StaticPropertyAlternative {
        if (!data) {
            return data;
        }
        const instance = target || new StaticPropertyAlternative();
        super.fromData(data, instance);
        instance.elementId = data.elementId;
        instance.selected = data.selected;
        instance.staticProperty = StaticProperty.fromDataUnion(
            data.staticProperty,
        );
        return instance;
    }
}

export class StaticPropertyAlternatives extends StaticProperty {
    '@class': 'org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives';
    'alternatives': StaticPropertyAlternative[];

    static 'fromData'(
        data: StaticPropertyAlternatives,
        target?: StaticPropertyAlternatives,
    ): StaticPropertyAlternatives {
        if (!data) {
            return data;
        }
        const instance = target || new StaticPropertyAlternatives();
        super.fromData(data, instance);
        instance.alternatives = __getCopyArrayFn(
            StaticPropertyAlternative.fromData,
        )(data.alternatives);
        return instance;
    }
}

export interface Storable {
    elementId: string;
    rev: string;
}

export class StreamPipesApplicationPackage {
    adapters: string[];
    assets: string[];
    dashboards: string[];
    dataLakeMeasures: string[];
    dataSources: string[];
    dataViews: string[];
    files: string[];
    genericStorageDocuments: string[];
    pipelines: string[];
    requiredAdapterAppIds: string[];
    requiredDataSinkAppIds: string[];
    requiredProcessorAppIds: string[];

    static fromData(
        data: StreamPipesApplicationPackage,
        target?: StreamPipesApplicationPackage,
    ): StreamPipesApplicationPackage {
        if (!data) {
            return data;
        }
        const instance = target || new StreamPipesApplicationPackage();
        instance.adapters = __getCopyArrayFn(__identity<string>())(
            data.adapters,
        );
        instance.assets = __getCopyArrayFn(__identity<string>())(data.assets);
        instance.dashboards = __getCopyArrayFn(__identity<string>())(
            data.dashboards,
        );
        instance.dataLakeMeasures = __getCopyArrayFn(__identity<string>())(
            data.dataLakeMeasures,
        );
        instance.dataSources = __getCopyArrayFn(__identity<string>())(
            data.dataSources,
        );
        instance.dataViews = __getCopyArrayFn(__identity<string>())(
            data.dataViews,
        );
        instance.files = __getCopyArrayFn(__identity<string>())(data.files);
        instance.genericStorageDocuments = __getCopyArrayFn(
            __identity<string>(),
        )(data.genericStorageDocuments);
        instance.pipelines = __getCopyArrayFn(__identity<string>())(
            data.pipelines,
        );
        instance.requiredAdapterAppIds = __getCopyArrayFn(__identity<string>())(
            data.requiredAdapterAppIds,
        );
        instance.requiredDataSinkAppIds = __getCopyArrayFn(
            __identity<string>(),
        )(data.requiredDataSinkAppIds);
        instance.requiredProcessorAppIds = __getCopyArrayFn(
            __identity<string>(),
        )(data.requiredProcessorAppIds);
        return instance;
    }
}

export class SuccessMessage extends Message {
    static fromData(
        data: SuccessMessage,
        target?: SuccessMessage,
    ): SuccessMessage {
        if (!data) {
            return data;
        }
        const instance = target || new SuccessMessage();
        super.fromData(data, instance);
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class TimestampTranfsformationRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.TimestampTranfsformationRuleDescription';
    'formatString': string;
    'mode': string;
    'multiplier': number;
    'runtimeKey': string;

    static 'fromData'(
        data: TimestampTranfsformationRuleDescription,
        target?: TimestampTranfsformationRuleDescription,
    ): TimestampTranfsformationRuleDescription {
        if (!data) {
            return data;
        }
        const instance =
            target || new TimestampTranfsformationRuleDescription();
        super.fromData(data, instance);
        instance.formatString = data.formatString;
        instance.mode = data.mode;
        instance.multiplier = data.multiplier;
        instance.runtimeKey = data.runtimeKey;
        return instance;
    }
}

export class TopologyEdge {
    attributes: EndpointAttribute[];
    relation: string;
    source: string;
    target: string;

    static fromData(data: TopologyEdge, target?: TopologyEdge): TopologyEdge {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyEdge();
        instance.attributes = __getCopyArrayFn(EndpointAttribute.fromData)(
            data.attributes,
        );
        instance.relation = data.relation;
        instance.source = data.source;
        instance.target = data.target;
        return instance;
    }
}

export class TopologyFinding {
    message: string;
    nodeId: string;
    reason: string;
    relatedNodeIds: string[];
    rule: string;
    severity: TopologyFindingSeverity;

    static fromData(
        data: TopologyFinding,
        target?: TopologyFinding,
    ): TopologyFinding {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyFinding();
        instance.message = data.message;
        instance.nodeId = data.nodeId;
        instance.reason = data.reason;
        instance.relatedNodeIds = __getCopyArrayFn(__identity<string>())(
            data.relatedNodeIds,
        );
        instance.rule = data.rule;
        instance.severity = data.severity;
        return instance;
    }
}

export class TopologyFindingRuleDescription {
    contributedBy: string;
    description: string;
    id: string;
    label: string;

    static fromData(
        data: TopologyFindingRuleDescription,
        target?: TopologyFindingRuleDescription,
    ): TopologyFindingRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyFindingRuleDescription();
        instance.contributedBy = data.contributedBy;
        instance.description = data.description;
        instance.id = data.id;
        instance.label = data.label;
        return instance;
    }
}

export class TopologyFindings {
    failedRules: string[];
    findings: TopologyFinding[];
    nodeTypes: TopologyNodeType[];
    nodes: TopologyNode[];
    rules: TopologyFindingRuleDescription[];

    static fromData(
        data: TopologyFindings,
        target?: TopologyFindings,
    ): TopologyFindings {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyFindings();
        instance.failedRules = __getCopyArrayFn(__identity<string>())(
            data.failedRules,
        );
        instance.findings = __getCopyArrayFn(TopologyFinding.fromData)(
            data.findings,
        );
        instance.nodeTypes = __getCopyArrayFn(TopologyNodeType.fromData)(
            data.nodeTypes,
        );
        instance.nodes = __getCopyArrayFn(TopologyNode.fromData)(data.nodes);
        instance.rules = __getCopyArrayFn(
            TopologyFindingRuleDescription.fromData,
        )(data.rules);
        return instance;
    }
}

export class TopologyGraph {
    edges: TopologyEdge[];
    nodeTypes: TopologyNodeType[];
    nodes: TopologyNode[];
    truncated: boolean;

    static fromData(
        data: TopologyGraph,
        target?: TopologyGraph,
    ): TopologyGraph {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyGraph();
        instance.edges = __getCopyArrayFn(TopologyEdge.fromData)(data.edges);
        instance.nodeTypes = __getCopyArrayFn(TopologyNodeType.fromData)(
            data.nodeTypes,
        );
        instance.nodes = __getCopyArrayFn(TopologyNode.fromData)(data.nodes);
        instance.truncated = data.truncated;
        return instance;
    }
}

export class TopologyNode {
    assetIds: string[];
    attributes: { [index: string]: string };
    elementId: string;
    id: string;
    label: string;
    status: TopologyNodeStatus;
    type: string;

    static fromData(data: TopologyNode, target?: TopologyNode): TopologyNode {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyNode();
        instance.assetIds = __getCopyArrayFn(__identity<string>())(
            data.assetIds,
        );
        instance.attributes = __getCopyObjectFn(__identity<string>())(
            data.attributes,
        );
        instance.elementId = data.elementId;
        instance.id = data.id;
        instance.label = data.label;
        instance.status = data.status;
        instance.type = data.type;
        return instance;
    }
}

export class TopologyNodeType {
    contributedBy: string;
    detailRoute: string;
    icon: string;
    id: string;
    label: string;
    layer: TopologyLayer;

    static fromData(
        data: TopologyNodeType,
        target?: TopologyNodeType,
    ): TopologyNodeType {
        if (!data) {
            return data;
        }
        const instance = target || new TopologyNodeType();
        instance.contributedBy = data.contributedBy;
        instance.detailRoute = data.detailRoute;
        instance.icon = data.icon;
        instance.id = data.id;
        instance.label = data.label;
        instance.layer = data.layer;
        return instance;
    }
}

export class TransformOperation {
    mappingPropertyInternalName: string;
    sourceStaticProperty: string;
    targetValue: string;
    transformationScope: string;

    static fromData(
        data: TransformOperation,
        target?: TransformOperation,
    ): TransformOperation {
        if (!data) {
            return data;
        }
        const instance = target || new TransformOperation();
        instance.mappingPropertyInternalName = data.mappingPropertyInternalName;
        instance.sourceStaticProperty = data.sourceStaticProperty;
        instance.targetValue = data.targetValue;
        instance.transformationScope = data.transformationScope;
        return instance;
    }
}

export class TransformOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.TransformOutputStrategy';
    'transformOperations': TransformOperation[];

    static 'fromData'(
        data: TransformOutputStrategy,
        target?: TransformOutputStrategy,
    ): TransformOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new TransformOutputStrategy();
        super.fromData(data, instance);
        instance.transformOperations = __getCopyArrayFn(
            TransformOperation.fromData,
        )(data.transformOperations);
        return instance;
    }
}

export class TransformationConfig {
    inputs: { [index: string]: any }[];
    language: string;
    outputs: { [index: string]: any }[];
    reduceEventRateRule: ReduceEventRateRule;
    removeDuplicateRule: RemoveDuplicateRule;
    script: string;
    scriptActive: boolean;

    static fromData(
        data: TransformationConfig,
        target?: TransformationConfig,
    ): TransformationConfig {
        if (!data) {
            return data;
        }
        const instance = target || new TransformationConfig();
        instance.inputs = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.inputs);
        instance.language = data.language;
        instance.outputs = __getCopyArrayFn(
            __getCopyObjectFn(__identity<any>()),
        )(data.outputs);
        instance.reduceEventRateRule = ReduceEventRateRule.fromData(
            data.reduceEventRateRule,
        );
        instance.removeDuplicateRule = RemoveDuplicateRule.fromData(
            data.removeDuplicateRule,
        );
        instance.script = data.script;
        instance.scriptActive = data.scriptActive;
        return instance;
    }
}

export class TreeInputNode {
    children: TreeInputNode[];
    dataNode: boolean;
    internalNodeName: string;
    nodeMetadata: { [index: string]: any };
    nodeName: string;
    selected: boolean;

    static fromData(
        data: TreeInputNode,
        target?: TreeInputNode,
    ): TreeInputNode {
        if (!data) {
            return data;
        }
        const instance = target || new TreeInputNode();
        instance.children = __getCopyArrayFn(TreeInputNode.fromData)(
            data.children,
        );
        instance.dataNode = data.dataNode;
        instance.internalNodeName = data.internalNodeName;
        instance.nodeMetadata = __getCopyObjectFn(__identity<any>())(
            data.nodeMetadata,
        );
        instance.nodeName = data.nodeName;
        instance.selected = data.selected;
        return instance;
    }
}

/**
 * @deprecated since 0.99.0, for removal
 */
export class UnitTransformRuleDescription extends ValueTransformationRuleDescription {
    '@class': 'org.apache.streampipes.model.connect.rules.value.UnitTransformRuleDescription';
    'fromUnitRessourceURL': string;
    'runtimeKey': string;
    'toUnitRessourceURL': string;

    static 'fromData'(
        data: UnitTransformRuleDescription,
        target?: UnitTransformRuleDescription,
    ): UnitTransformRuleDescription {
        if (!data) {
            return data;
        }
        const instance = target || new UnitTransformRuleDescription();
        super.fromData(data, instance);
        instance.fromUnitRessourceURL = data.fromUnitRessourceURL;
        instance.runtimeKey = data.runtimeKey;
        instance.toUnitRessourceURL = data.toUnitRessourceURL;
        return instance;
    }
}

export class UserDefinedOutput {
    fieldName: string;
    runtimeType: string;
    semanticType: string;

    static fromData(
        data: UserDefinedOutput,
        target?: UserDefinedOutput,
    ): UserDefinedOutput {
        if (!data) {
            return data;
        }
        const instance = target || new UserDefinedOutput();
        instance.fieldName = data.fieldName;
        instance.runtimeType = data.runtimeType;
        instance.semanticType = data.semanticType;
        return instance;
    }
}

export class UserDefinedOutputStrategy extends OutputStrategy {
    '@class': 'org.apache.streampipes.model.output.UserDefinedOutputStrategy';
    'eventProperties': EventPropertyUnion[];

    static 'fromData'(
        data: UserDefinedOutputStrategy,
        target?: UserDefinedOutputStrategy,
    ): UserDefinedOutputStrategy {
        if (!data) {
            return data;
        }
        const instance = target || new UserDefinedOutputStrategy();
        super.fromData(data, instance);
        instance.eventProperties = __getCopyArrayFn(
            EventProperty.fromDataUnion,
        )(data.eventProperties);
        return instance;
    }
}

export class UserInfo {
    darkMode: boolean;
    displayName: string;
    hasAcknowledged: boolean;
    language: string;
    roles: string[];
    showTutorial: boolean;
    username: string;

    static fromData(data: UserInfo, target?: UserInfo): UserInfo {
        if (!data) {
            return data;
        }
        const instance = target || new UserInfo();
        instance.darkMode = data.darkMode;
        instance.displayName = data.displayName;
        instance.hasAcknowledged = data.hasAcknowledged;
        instance.language = data.language;
        instance.roles = __getCopyArrayFn(__identity<string>())(data.roles);
        instance.showTutorial = data.showTutorial;
        instance.username = data.username;
        return instance;
    }
}

export class WildcardTopicDefinition extends TopicDefinition {
    '@class': 'org.apache.streampipes.model.grounding.WildcardTopicDefinition';
    'wildcardTopicMappings': WildcardTopicMapping[];
    'wildcardTopicName': string;

    static 'fromData'(
        data: WildcardTopicDefinition,
        target?: WildcardTopicDefinition,
    ): WildcardTopicDefinition {
        if (!data) {
            return data;
        }
        const instance = target || new WildcardTopicDefinition();
        super.fromData(data, instance);
        instance.wildcardTopicMappings = __getCopyArrayFn(
            WildcardTopicMapping.fromData,
        )(data.wildcardTopicMappings);
        instance.wildcardTopicName = data.wildcardTopicName;
        return instance;
    }
}

export class WildcardTopicMapping {
    mappedRuntimeName: string;
    mappingId: string;
    selectedMapping: string;
    topicParameterType: string;

    static fromData(
        data: WildcardTopicMapping,
        target?: WildcardTopicMapping,
    ): WildcardTopicMapping {
        if (!data) {
            return data;
        }
        const instance = target || new WildcardTopicMapping();
        instance.mappedRuntimeName = data.mappedRuntimeName;
        instance.mappingId = data.mappingId;
        instance.selectedMapping = data.selectedMapping;
        instance.topicParameterType = data.topicParameterType;
        return instance;
    }
}

export type CertificateState = 'REJECTED' | 'TRUSTED';

export type ConfigurationScope =
    | 'CONTAINER_STARTUP_CONFIG'
    | 'CONTAINER_GLOBAL_CONFIG'
    | 'PIPELINE_ELEMENT_CONFIG';

export type DataExplorerWidgetHealthStatus = 'OK' | 'REQUIRES_ATTENTION';

export type DatasetMetadataSchemaUpdateStrategy =
    'UPDATE_SCHEMA' | 'EXTEND_EXISTING_SCHEMA';

export type EdgeValidationStatusType = 'COMPLETE' | 'INCOMPLETE' | 'INVALID';

export type EndpointDirection = 'INBOUND' | 'OUTBOUND';

export type EndpointResolutionModelType = 'ADAPTER' | 'DATA_SINK';

export type EndpointResolutionStatus = 'OK' | 'UNSUPPORTED' | 'FAILED';

export type EventPropertyUnion =
    EventPropertyList | EventPropertyNested | EventPropertyPrimitive;

export type FieldStatus = 'GOOD' | 'BAD';

export type Isa95Type =
    | 'PROCESS_CELL'
    | 'PRODUCTION_UNIT'
    | 'PRODUCTION_LINE'
    | 'STORAGE_ZONE'
    | 'UNIT'
    | 'WORK_CELL'
    | 'STORAGE_UNIT'
    | 'OTHER';

export type MapLayerType = 'TILE' | 'VECTOR';

export type MappingPropertyUnion = MappingPropertyNary | MappingPropertyUnary;

export type OneOfStaticPropertyUnion = RuntimeResolvableOneOfStaticProperty;

export type OutputStrategyUnion =
    | AppendOutputStrategy
    | CustomOutputStrategy
    | CustomTransformOutputStrategy
    | FixedOutputStrategy
    | KeepOutputStrategy
    | ListOutputStrategy
    | TransformOutputStrategy
    | UserDefinedOutputStrategy;

export type PipelineHealthStatus =
    'OK' | 'REQUIRES_ATTENTION' | 'HANDLE_MEASUREMENT_UPDATE' | 'FAILURE';

export type PropertyScope =
    'HEADER_PROPERTY' | 'DIMENSION_PROPERTY' | 'MEASUREMENT_PROPERTY' | 'NONE';

export type ProviderType = 'FOLDER' | 'S3';

export type RetentionAction = 'DELETE' | 'SAVE' | 'SAVEDELETE';

export type RetentionInterval = 'DAILY' | 'MONTHLY' | 'WEEKLY';

export type SelectionStaticPropertyUnion =
    AnyStaticProperty | OneOfStaticProperty;

export type SpLogLevel = 'INFO' | 'WARN' | 'ERROR';

export type SpQueryStatus = 'OK' | 'TOO_MUCH_DATA';

export type SpServiceStatus =
    'REGISTERED' | 'MIGRATING' | 'HEALTHY' | 'UNHEALTHY';

export type SpServiceTagPrefix =
    | 'SP_GROUP'
    | 'CUSTOM'
    | 'ADAPTER'
    | 'DATA_STREAM'
    | 'DATA_PROCESSOR'
    | 'DATA_SINK';

export type StaticPropertyType =
    | 'AnyStaticProperty'
    | 'CodeInputStaticProperty'
    | 'CollectionStaticProperty'
    | 'ColorPickerStaticProperty'
    | 'DomainStaticProperty'
    | 'FreeTextStaticProperty'
    | 'FileStaticProperty'
    | 'MappingPropertyUnary'
    | 'MappingPropertyNary'
    | 'MatchingStaticProperty'
    | 'OneOfStaticProperty'
    | 'RuntimeResolvableAnyStaticProperty'
    | 'RuntimeResolvableGroupStaticProperty'
    | 'RuntimeResolvableOneOfStaticProperty'
    | 'RuntimeResolvableTreeInputStaticProperty'
    | 'StaticPropertyGroup'
    | 'StaticPropertyAlternatives'
    | 'StaticPropertyAlternative'
    | 'SecretStaticProperty'
    | 'SlideToggleStaticProperty';

export type StaticPropertyUnion =
    | AnyStaticProperty
    | CodeInputStaticProperty
    | CollectionStaticProperty
    | ColorPickerStaticProperty
    | FileStaticProperty
    | FreeTextStaticProperty
    | MappingPropertyUnary
    | MappingPropertyNary
    | MatchingStaticProperty
    | OneOfStaticProperty
    | RuntimeResolvableAnyStaticProperty
    | RuntimeResolvableOneOfStaticProperty
    | RuntimeResolvableTreeInputStaticProperty
    | SecretStaticProperty
    | StaticPropertyAlternative
    | StaticPropertyAlternatives
    | StaticPropertyGroup
    | SlideToggleStaticProperty
    | RuntimeResolvableGroupStaticProperty;

export type StreamTransformationRuleDescriptionUnion =
    | EventRateTransformationRuleDescription
    | RemoveDuplicatesTransformationRuleDescription;

export type TopicDefinitionUnion =
    SimpleTopicDefinition | WildcardTopicDefinition;

export type TopologyFindingSeverity = 'ERROR' | 'WARNING' | 'INFO';

export type TopologyLayer =
    'SOURCE' | 'INGEST' | 'PROCESS' | 'STORE' | 'CONSUME' | 'PRESENT';

export type TopologyNodeStatus =
    'RUNNING' | 'STOPPED' | 'WARNING' | 'ERROR' | 'NONE';

export type TransformationRuleDescriptionUnion =
    | AddTimestampRuleDescription
    | AddValueTransformationRuleDescription
    | TimestampTranfsformationRuleDescription
    | UnitTransformRuleDescription
    | EventRateTransformationRuleDescription
    | RemoveDuplicatesTransformationRuleDescription
    | DeleteRuleDescription
    | RenameRuleDescription
    | RegexTransformationRuleDescription
    | MoveRuleDescription
    | ChangeDatatypeTransformationRuleDescription
    | CorrectionValueTransformationRuleDescription;

export type TransportProtocolUnion =
    | KafkaTransportProtocol
    | MqttTransportProtocol
    | NatsTransportProtocol
    | PulsarTransportProtocol;

export type ValidationInfoLevel = 'INFO' | 'ERROR';

export type ValueSpecificationUnion = QuantitativeValue | Enumeration;

export type ValueTransformationRuleDescriptionUnion =
    | AddTimestampRuleDescription
    | AddValueTransformationRuleDescription
    | TimestampTranfsformationRuleDescription
    | UnitTransformRuleDescription
    | CorrectionValueTransformationRuleDescription
    | RegexTransformationRuleDescription;

function __getCopyArrayFn<T>(itemCopyFn: (item: T) => T): (array: T[]) => T[] {
    return (array: T[]) => __copyArray(array, itemCopyFn);
}

function __copyArray<T>(array: T[], itemCopyFn: (item: T) => T): T[] {
    return array && array.map(item => item && itemCopyFn(item));
}

function __getCopyObjectFn<T>(
    itemCopyFn: (item: T) => T,
): (object: { [index: string]: T }) => { [index: string]: T } {
    return (object: { [index: string]: T }) => __copyObject(object, itemCopyFn);
}

function __copyObject<T>(
    object: { [index: string]: T },
    itemCopyFn: (item: T) => T,
): { [index: string]: T } {
    if (!object) {
        return object;
    }
    const result: any = {};
    for (const key in object) {
        if (object.hasOwnProperty(key)) {
            const value = object[key];
            result[key] = value && itemCopyFn(value);
        }
    }
    return result;
}

function __identity<T>(): (value: T) => T {
    return value => value;
}
