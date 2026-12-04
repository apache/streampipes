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

package org.apache.streampipes.service.core.storage;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDashboardStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.function.IFunctionStateStorage;
import org.apache.streampipes.storage.api.pipeline.ICompactPipelineTemplateStorage;
import org.apache.streampipes.storage.api.pipeline.IDataProcessorStorage;
import org.apache.streampipes.storage.api.pipeline.IDataSinkStorage;
import org.apache.streampipes.storage.api.pipeline.IDataStreamStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineCanvasMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementTemplateStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.system.IAssetStorage;
import org.apache.streampipes.storage.api.system.ICertificateStorage;
import org.apache.streampipes.storage.api.system.IExtensionsServiceConfigurationStorage;
import org.apache.streampipes.storage.api.system.IExtensionsServiceStorage;
import org.apache.streampipes.storage.api.system.IFileMetadataStorage;
import org.apache.streampipes.storage.api.system.IGenericStorage;
import org.apache.streampipes.storage.api.system.IImageStorage;
import org.apache.streampipes.storage.api.system.ISpCoreConfigurationStorage;
import org.apache.streampipes.storage.api.system.ITransformationScriptTemplateStorage;
import org.apache.streampipes.storage.api.user.IFavoriteStorage;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;
import org.apache.streampipes.storage.api.user.IPasswordRecoveryTokenStorage;
import org.apache.streampipes.storage.api.user.IPermissionStorage;
import org.apache.streampipes.storage.api.user.IPrivilegeStorage;
import org.apache.streampipes.storage.api.user.IRefreshTokenStorage;
import org.apache.streampipes.storage.api.user.IRoleStorage;
import org.apache.streampipes.storage.api.user.IUserActivationTokenStorage;
import org.apache.streampipes.storage.api.user.IUserGroupStorage;
import org.apache.streampipes.storage.api.user.IUserStorage;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.impl.connect.AdapterDescriptionStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.connect.AdapterInstanceStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.explorer.ChartStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.explorer.DashboardStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.explorer.DatasetMetadataStorage;
import org.apache.streampipes.storage.couchdb.impl.function.FunctionStateStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.CompactPipelineTemplateStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.DataProcessorStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.DataSinkStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.DataStreamStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.PipelineCanvasMetadataStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.PipelineElementDescriptionStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.PipelineElementTemplateStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.pipeline.PipelineStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.AssetStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.CertificateStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.CoreConfigurationStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.ExtensionsServiceConfigurationStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.ExtensionsServiceStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.FileMetadataStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.GenericStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.ImageStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.system.TransformationScriptTemplateStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.FavoriteStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.topology.EndpointResolutionStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.PasswordRecoveryTokenStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.PermissionStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.PrivilegeStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.RefreshTokenStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.RoleStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.UserActivationTokenStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.UserGroupStorageImpl;
import org.apache.streampipes.storage.couchdb.impl.user.UserStorage;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
@EnableCaching
public class StorageApiConfiguration {

  private final CouchDbStores stores;
  private final boolean chartCacheEnabled;
  private final boolean permissionCacheEnabled;
  private final boolean adapterCacheEnabled;
  private final boolean dashboardCacheEnabled;
  private final boolean pipelineCacheEnabled;
  private final boolean datasetMetadataCacheEnabled;
  private final boolean roleCacheEnabled;
  private final boolean userGroupCacheEnabled;
  private final boolean privilegeCacheEnabled;
  private final boolean userCacheEnabled;
  private final boolean coreConfigurationCacheEnabled;

  public StorageApiConfiguration(
      CouchDbStores stores,
      @Value("${streampipes.storage.cache.data-explorer-widgets.enabled:true}") boolean chartCacheEnabled,
      @Value("${streampipes.storage.cache.permissions.enabled:true}") boolean permissionCacheEnabled,
      @Value("${streampipes.storage.cache.adapters.enabled:true}") boolean adapterCacheEnabled,
      @Value("${streampipes.storage.cache.dashboards.enabled:true}") boolean dashboardCacheEnabled,
      @Value("${streampipes.storage.cache.pipelines.enabled:true}") boolean pipelineCacheEnabled,
      @Value("${streampipes.storage.cache.data-lake-measures.enabled:true}") boolean datasetMetadataCacheEnabled,
      @Value("${streampipes.storage.cache.roles.enabled:true}") boolean roleCacheEnabled,
      @Value("${streampipes.storage.cache.user-groups.enabled:true}") boolean userGroupCacheEnabled,
      @Value("${streampipes.storage.cache.privileges.enabled:true}") boolean privilegeCacheEnabled,
      @Value("${streampipes.storage.cache.users.enabled:true}") boolean userCacheEnabled,
      @Value("${streampipes.storage.cache.core-configuration.enabled:true}") boolean coreConfigurationCacheEnabled) {
    this.stores = stores;
    this.chartCacheEnabled = chartCacheEnabled;
    this.permissionCacheEnabled = permissionCacheEnabled;
    this.adapterCacheEnabled = adapterCacheEnabled;
    this.dashboardCacheEnabled = dashboardCacheEnabled;
    this.pipelineCacheEnabled = pipelineCacheEnabled;
    this.datasetMetadataCacheEnabled = datasetMetadataCacheEnabled;
    this.roleCacheEnabled = roleCacheEnabled;
    this.userGroupCacheEnabled = userGroupCacheEnabled;
    this.privilegeCacheEnabled = privilegeCacheEnabled;
    this.userCacheEnabled = userCacheEnabled;
    this.coreConfigurationCacheEnabled = coreConfigurationCacheEnabled;
  }

  @Bean
  public IFunctionStateStorage functionStateStorage() {
    return new FunctionStateStorageImpl(stores);
  }

  @Bean
  public IFavoriteStorage favoriteStorage() {
    return new FavoriteStorageImpl(stores);
  }

  @Bean
  public IChartStorage chartStorage(CacheManager cacheManager) {
    IChartStorage delegate = new ChartStorageImpl(stores);
    return chartCacheEnabled ? new CachedChartStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IPermissionStorage permissionStorage(CacheManager cacheManager) {
    IPermissionStorage delegate = new PermissionStorageImpl(stores, "users/permissions");
    return permissionCacheEnabled ? new CachedPermissionStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  @Primary
  public IAdapterStorage adapterStorage(CacheManager cacheManager) {
    IAdapterStorage delegate = new AdapterInstanceStorageImpl(stores);
    return adapterCacheEnabled ? new CachedAdapterStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IDashboardStorage dashboardStorage(CacheManager cacheManager) {
    IDashboardStorage delegate = new DashboardStorageImpl(stores);
    return dashboardCacheEnabled ? new CachedDashboardStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IAssetStorage assetStorage() {
    return new AssetStorageImpl(stores);
  }

  @Bean
  public ISpCoreConfigurationStorage coreConfigurationStorage(CacheManager cacheManager) {
    ISpCoreConfigurationStorage delegate = new CoreConfigurationStorageImpl(stores);
    return coreConfigurationCacheEnabled ? new CachedSpCoreConfigurationStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IFileMetadataStorage fileMetadataStorage() {
    return new FileMetadataStorageImpl(stores);
  }

  @Bean
  public IPipelineStorage pipelineStorage(CacheManager cacheManager) {
    IPipelineStorage delegate = new PipelineStorageImpl(stores);
    return pipelineCacheEnabled ? new CachedPipelineStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IDatasetMetadataStorage datasetStorage(CacheManager cacheManager) {
    IDatasetMetadataStorage delegate = new DatasetMetadataStorage(
        stores.gson(CouchDbStores.DATA_LAKE_DB_NAME),
        DatasetMetadata.class
    );
    return datasetMetadataCacheEnabled ? new CachedDatasetMetadataStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IRoleStorage roleStorage(CacheManager cacheManager) {
    IRoleStorage delegate = new RoleStorageImpl(stores);
    return roleCacheEnabled ? new CachedRoleStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IUserGroupStorage userGroupStorage(CacheManager cacheManager) {
    IUserGroupStorage delegate = new UserGroupStorageImpl(stores);
    return userGroupCacheEnabled ? new CachedUserGroupStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IPrivilegeStorage privilegeStorage(CacheManager cacheManager) {
    IPrivilegeStorage delegate = new PrivilegeStorageImpl(stores);
    return privilegeCacheEnabled ? new CachedPrivilegeStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IUserStorage userStorage(CacheManager cacheManager) {
    IUserStorage delegate = new UserStorage(stores);
    return userCacheEnabled ? new CachedUserStorage(delegate, cacheManager) : delegate;
  }

  @Bean
  public IAdapterStorage adapterDescriptionStorage() {
    return new AdapterDescriptionStorageImpl(stores);
  }

  @Bean
  public IGenericStorage genericStorage() {
    return new GenericStorageImpl(stores);
  }

  @Bean
  public IImageStorage imageStorage() {
    return new ImageStorageImpl(stores);
  }

  @Bean
  public IPipelineElementTemplateStorage pipelineElementTemplateStorage() {
    return new PipelineElementTemplateStorageImpl(stores);
  }

  @Bean
  public IPipelineCanvasMetadataStorage pipelineCanvasMetadataStorage() {
    return new PipelineCanvasMetadataStorageImpl(stores);
  }

  @Bean
  public IPipelineElementDescriptionStorage pipelineElementDescriptionStorage(
      IDataProcessorStorage dataProcessorStorage,
      IDataStreamStorage dataStreamStorage,
      IDataSinkStorage dataSinkStorage,
      @Qualifier("adapterDescriptionStorage") IAdapterStorage adapterDescriptionStorage) {
    return new PipelineElementDescriptionStorageImpl(
        dataProcessorStorage, dataStreamStorage, dataSinkStorage, adapterDescriptionStorage);
  }

  @Bean
  public IDataProcessorStorage dataProcessorStorage() {
    return new DataProcessorStorageImpl(stores);
  }

  @Bean
  public IDataSinkStorage dataSinkStorage() {
    return new DataSinkStorageImpl(stores);
  }

  @Bean
  public IDataStreamStorage dataStreamStorage() {
    return new DataStreamStorageImpl(stores);
  }

  @Bean
  public IPasswordRecoveryTokenStorage passwordRecoveryTokenStorage() {
    return new PasswordRecoveryTokenStorageImpl(stores);
  }

  @Bean
  public IUserActivationTokenStorage userActivationTokenStorage() {
    return new UserActivationTokenStorageImpl(stores);
  }

  @Bean
  public IRefreshTokenStorage refreshTokenStorage() {
    return new RefreshTokenStorageImpl(stores);
  }

  @Bean
  public IExtensionsServiceStorage extensionsServiceStorage() {
    return new ExtensionsServiceStorageImpl(stores);
  }

  @Bean
  public IExtensionsServiceConfigurationStorage extensionsServiceConfigurationStorage() {
    return new ExtensionsServiceConfigurationStorageImpl(stores);
  }

  @Bean
  public ICompactPipelineTemplateStorage pipelineTemplateStorage() {
    return new CompactPipelineTemplateStorageImpl(stores);
  }

  @Bean
  public ICertificateStorage certificateStorage() {
    return new CertificateStorageImpl(stores);
  }

  @Bean
  public IEndpointResolutionStorage endpointResolutionStorage() {
    return new EndpointResolutionStorageImpl(stores);
  }

  @Bean
  public ITransformationScriptTemplateStorage transformationScriptTemplateStorage() {
    return new TransformationScriptTemplateStorageImpl(stores);
  }
}
