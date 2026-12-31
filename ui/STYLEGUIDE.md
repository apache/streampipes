<!--
  ~ Licensed to the Apache Software Foundation (ASF) under one or more
  ~ contributor license agreements.  See the NOTICE file distributed with
  ~ this work for additional information regarding copyright ownership.
  ~ The ASF licenses this file to You under the Apache License, Version 2.0
  ~ (the "License"); you may not use this file except in compliance with
  ~ the License.  You may obtain a copy of the License at
  ~
  ~    http://www.apache.org/licenses/LICENSE-2.0
  ~
  ~ Unless required by applicable law or agreed to in writing, software
  ~ distributed under the License is distributed on an "AS IS" BASIS,
  ~ WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  ~ See the License for the specific language governing permissions and
  ~ limitations under the License.
  ~
  -->

# UI Styleguide for B2B Angular Application

Welcome to the UI Styleguide for Apache StreamPipes.  
This guide defines the visual language, interaction patterns, components, and coding standards that ensure a consistent and scalable user experience.

This guide is the place for concrete component usage and markup. Tokens, colour roles, the
typography scale, elevation and the named design rules are defined in the repository-root
`DESIGN.md`, which is normative when the two disagree; product intent and anti-references
are in `PRODUCT.md`.

---

### Design Tokens

- Color tokens: \_theme-colors.scss (can be overridden by users for individual theming)
- Custom variables: \_custom-variables.scss (can be overriden by users for individual theming)
- General variables: \_variables.scss
- Typography: \_typography.scss
- Spacing: \_spacing.scss

#### Deployment branding

Set optional properties in the deployment's `_custom-variables.scss`. Use
`:root` for shared values and `.light-mode` and `.dark-mode` for colors
that depend on the surface. Keep foreground and background pairs together.

| Property                                                                                                | Applies to                                                                                                                  |
| ------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------- |
| `--font-family`                                                                                         | Full font stack for body, headings, navigation, shared controls and Material. Supply the font files in the consuming build. |
| `--color-canvas`, `--color-surface`                                                                     | Main content background and Material surfaces                                                                               |
| `--color-on-surface`, `--color-on-surface-variant`                                                      | Main text and secondary Material text                                                                                       |
| `--color-on-primary`                                                                                    | Foreground on primary surfaces                                                                                              |
| `--color-action`, `--color-on-action`                                                                   | Filled primary buttons, including hover and pressed states. Links and focus retain the primary role.                        |
| `--color-menubar-icon-selected`                                                                         | Selected navigation icon in both sidebar widths                                                                             |
| `--color-tab-indicator`                                                                                 | Active underline in Material tabs and `sp-page-nav-tabs`                                                                    |
| `--color-on-success`, `--color-on-warning`, `--color-on-error`, `--color-on-info`, `--color-on-neutral` | Foreground on solid semantic surfaces.                                                                                      |

Deployments that provide their own `AppConstants` can set `LOGO_URL` for
login, setup, startup and kiosk screens and `NAVIGATION_LOGO_URL` for the
sidebar. Package those assets with the app, for example as
`assets/img/sp/brand.svg`. Each omitted path uses its existing PNG.
The `spAppLogo` directive reads `APP_NAME` for alternative text.

### 4. UI Components

#### Basic Layouts

Page-level views use `sp-basic-view` as their full-height shell. Hide its
legacy toolbar when the page has a title and compose the page identity,
navigation, and content in this order:

```html
<sp-basic-view [hideNavbar]="true" [padding]="true">
  <sp-page-header
    [title]="pageTitle"
    [description]="pageDescription"
    icon="settings"
    iconColor="var(--color-primary)"
    [backLinkTarget]="['overview']"
  >
    <span pageMeta><!-- Short status next to the title --></span>
    <div pageDetails><!-- Wrapping identifiers below the title --></div>
    <div pageActions>
      <!-- Page-wide actions -->
    </div>
  </sp-page-header>

  <sp-page-nav-tabs
    [spNavigationItems]="tabs"
    [activeLink]="activeLink"
    [ariaLabel]="'Details' | translate"
  ></sp-page-nav-tabs>

  <div class="page-content">
    <!-- Active view content -->
  </div>
</sp-basic-view>
```

Keep overview headers free of breadcrumbs. On a detail view set
`[backLinkTarget]` to the overview route, or use `<sp-page-header useBreadcrumb>`
when the view publishes a hierarchy through `SpBreadcrumbService`. The last
item represents the current page. The nearest linked parent supplies the
destination and accessible label for Back. Keep the view icon beside Back.
When a generic title such as “Edit pipeline” needs context, pass the pipeline
or plant name as the description. Omit it if the title already names the object.

Header actions share the title row while both fit. Allow grouped controls in
`pageActions` to wrap within the available width. Use the named `page-header`
container for compact controls so they also respond to sidebar changes.

Place the header and optional tabs directly inside the basic view. The shell
extends the header surface to both edges and adds one gap before the content
(`--space-lg`, or `--space-md` in narrow containers). Its `padding` input
controls the shared horizontal inset. Leave top spacing off the content.
If a wrapper component owns only the header, give its host the
`sp-page-identity` class. Headerless and embedded views keep their own layout.

For a canvas or split editor, place `sp-workspace-container` directly after
the header or route tabs. The workspace fills the remaining area without
an outer frame. Keep `[padding]="true"` for consistent header alignment.
Nested workspaces retain their frame. If tabs switch between a canvas and
a table, bind `[class.sp-page-workspace]` on their shared content wrapper
only while the canvas is active, as in Topology. The header's `workspace`
variant controls icon sizing independently of page spacing.

When multiple routes share the same identity and tabs, create a small feature
layout component around this composition and project route-specific content and
`pageActions` into it. This keeps loading, not-found, responsive, and header
metadata behavior consistent across sibling views.

`sp-basic-nav-tabs` is a legacy compatibility wrapper. Do not use it for new
page-level views or when migrating an existing view. Use `sp-page-nav-tabs`
below `sp-page-header` instead. It scrolls horizontally on narrow screens;
do not compress, wrap, or duplicate the tab row.

If the tabs switch local content rather than sibling routes, use Angular
Material tabs with the shared page-navigation treatment:

```html
<mat-tab-group class="sp-page-tabs" [mat-stretch-tabs]="false">
  <mat-tab>
    <ng-template mat-tab-label>
      <mat-icon aria-hidden="true">list</mat-icon>
      {{ 'Overview' | translate }}
      <span class="sp-page-tab-count">{{ items.length }}</span>
    </ng-template>
  </mat-tab>
  <mat-tab [label]="'Details' | translate"></mat-tab>
</mat-tab-group>
```

Icons and counts are optional. Route tabs use `itemIcon` and `count` on
`SpNavigationItem`. Local tabs use `MatTabLabel` as shown above.
Active page tab icons and underlines follow `--color-primary` in light and dark
mode by default. Themes can override `--color-page-canvas` and
`--color-page-tab-accent` independently of compact tabs and other surfaces.

Reserve `sp-page-tabs` for the primary tab row directly below
`sp-page-header`. Tabs embedded in dialogs, editors, or panels keep the default
compact Material styling.

#### Page stepper

For a multi-step page such as adapter creation, place a horizontal Material
stepper with the class `sp-page-stepper` directly after `sp-page-header` in the
basic view. The progress row shares the header background. Keep step content
inside the page gutters and place navigation actions below the panels.

#### Secondary Toolbar

Use `sp-secondary-toolbar` below `sp-page-header` (and page navigation, when
present) for content controls such as filters, view options, or selection actions.
Import `SpSecondaryToolbarComponent` from `@streampipes/shared-ui` into the
consuming component. It works without a workspace and projects arbitrary content:

```html
<sp-secondary-toolbar>
  <div class="flex-row flex-wrap justify-start items-center gap-sm">
    <button mat-flat-button class="btn-secondary" (click)="resetFilters()">
      {{ 'Reset filters' | translate }}
    </button>
    <!-- Additional filters or view controls -->
  </div>
</sp-secondary-toolbar>
```

The toolbar supplies the shared surface, bottom divider, and compact spacing.
The consumer owns control layout, accessible labels, and behavior. Set
`[padding]="false"` when projecting a component that already supplies spacing.
The page shell supplies the gap between the tabs and the toolbar.
An empty toolbar is hidden. `sp-workspace-container` uses this component internally;
existing content marked with `workspaceToolbar` needs no changes.

#### Headers and Titles

Use `sp-page-header` for the single page-level title. Give top-level domain
pages their established Material icon and semantic color variable. Colors must
come from the deployment theme; never resolve or hard-code a domain color in a
feature component.

Place page-wide actions, compact status labels, and copyable identifiers in the
`pageActions` slot. Repeated utility actions such as refresh should be icon-only
buttons with an accessible label and tooltip. Keep section-specific actions in
the corresponding `sp-split-section` action slot. For a wide toolbar, add `class="wrap-actions"`
to the section so the controls can move below the heading on narrow screens.

Use `sp-basic-header-title-component` only for embedded headings where a
`sp-split-section` is not appropriate:

```html
<sp-basic-header-title-component [title]="A" [description]="B" [level]="1">
</sp-basic-header-title-component>
```

Level can be either 1, 2 or 3. Do not use level 1 as a second page title below
`sp-page-header`. Prefer `sp-split-section` for titled content groups.

The component draws the heading mark, the short primary bar before the title
(DESIGN.md, "The Heading Mark Rule"). Never recreate it with a local
`border-left`; restyle it only through `--heading-mark-color`,
`--heading-mark-width`, `--heading-mark-radius` and `--heading-mark-gap`.

#### Sections

In some views it might make sense to organize the layout based on panels.

```html
<sp-split-section [title]="A" [subtitle]="B" [level]="2"> </sp-split-section>
```

Use level to control the size of the section header and margins.
In views with enough space, we use level=2. In dialogs and in dense layouts, we use level=3.

#### Inner panels

Use `sp-basic-inner-panel` for a bordered, titled block inside a page or a wizard step,
for example a group of settings or a preview. Its title is the same
`sp-basic-header-title-component` (with the heading mark) that `sp-split-section` uses;
pass an optional `description`. `level` is 2 (default) for panels that are sections of a
page or wizard step, and 3 for panels nested in a section or placed side by side, so the
panel title always stays above the field labels inside it. Project header actions with the `header` attribute.

```html
<sp-basic-inner-panel [panelTitle]="A" [description]="B">
  <button header mat-button>Action</button>
  ...
</sp-basic-inner-panel>
```

Use the default padding for forms, charts and KPI summaries. Chart headers stay
undivided even when they contain filters or actions. The header and body already
provide roughly 12–16 px between controls and content, so avoid extra top margins.

Use `padding="compact"` for lists that bring their own row spacing and
`padding="none"` for tables and previews that run to the panel edge. Both add a
divider under the header. In a panel that switches between a chart and a table,
bind `[padding]="showTable ? 'none' : 'default'"`. Keep column separators and
dividers between distinct sections inside the panel.

Set `[collapsible]="true"` and
bind `[(collapsed)]` for an optional block. Space stacked panels from the parent
(`flex-col gap-lg`); `innerPadding`, `outerMargin`, `headerHeight` and
`headerBackground` are deprecated.

#### Status

Use `sp-status-label` for the state of a resource, such as running or stopped. Hide
the text where space is tight, for example in table cells: the label then becomes
the tooltip and accessible name of the symbol. Use `sp-label` for values such as
counts, and for tags such as asset labels, which have no state.
All labels use the compact overview badge. Set `tone` for semantic colors
or `color` for an assigned color. Leave sizing, shape and casing to the
component. Labels wrap by default. In single-line cards set
`--sp-label-white-space: nowrap` and expose the full text in a tooltip.

```html
<sp-status-label tone="success" [label]="A"></sp-status-label>
<sp-status-label
  tone="success"
  [label]="A"
  [showLabel]="false"
></sp-status-label>
```

#### Overview cards

Use `sp-overview-card` for card views of overview pages. The shell provides the
title, description and surface; feature cards project their own icon, content and
actions. Unused slots collapse. The icon sits beside the title on the right. All
actions live in the footer: labelled `cardFooter` actions on the left, icon-only
`cardFooterActions` such as the preview and the action menu on the right. Use
`titleClickable` and `titleClick` when the title opens the resource, like a table
row does. Pass the module colour as `accentColor`. On hover and keyboard focus,
the card tints its border and icon and colours the title, without a shadow. A
checkbox in the `cardSelect` slot sits before the title; while it is checked, the
card shows a primary border and tint like a selected table row.

```html
<sp-overview-card [title]="A" [description]="B">
  <img cardIcon alt="" />
  <sp-overview-card-facts>
    <div spOverviewCardFact [label]="E">
      <sp-status-label tone="success" [label]="C"></sp-status-label>
    </div>
  </sp-overview-card-facts>
  <ng-container cardAssetContext></ng-container>
  <button cardFooter type="button" mat-flat-button class="btn-tertiary">
    <mat-icon aria-hidden="true">edit</mat-icon>
    <span>D</span>
  </button>
  <button cardFooterActions mat-icon-button>
    <mat-icon>more_vert</mat-icon>
  </button>
</sp-overview-card>
```

For catalogs, use `sp-overview-card-grid` with class `sp-catalog-grid` and
`sp-overview-card` with class `sp-catalog-card`. This keeps names readable in
narrower columns and aligns the footers within each row. Supply `[logoUrl]` and
project a fallback icon with `cardIcon`. Set `[headingLevel]="3"` when the
catalog sits below a section heading. Keep the grid outside the filter panel.

To add a card view to an `sp-table`, declare a `spTableCard` template. It adds the
cards toggle and renders the current page in an `sp-overview-card-grid`. Its
`actions`, `assetContext` and `selection` context values are the table's cell
templates, so the feature card link, the action menu and multi-select stay the
same in every view. The selection checkbox only renders with
`showSelectionCheckboxes`; the selection and its toolbar are shared by all view
modes. In card mode, the toolbar and filters share a single surface above the
grid. Cards sit directly on the page background, aligned with the toolbar and
paginator. Let `sp-table` handle this spacing and avoid wrapping the grid in
another panel. On cards, the asset context stays on one line and summarizes
further entries as `+N`. Set
`rememberViewMode` on overview pages to keep the chosen view mode and grouping in
local storage. The setting is shared, so cards chosen on one overview page also
open the others in cards; a table that lacks the mode shows its list.

```html
<ng-template
  spTableCard
  let-row
  let-actions="actions"
  let-assetContext="assetContext"
  let-select="selection"
>
  <sp-overview-card [title]="row.name">
    <ng-container
      cardSelect
      *ngTemplateOutlet="select; context: { $implicit: row }"
    ></ng-container>
    <ng-container
      cardFooterActions
      *ngTemplateOutlet="actions; context: { $implicit: row }"
    ></ng-container>
    <ng-container
      cardAssetContext
      *ngTemplateOutlet="assetContext; context: { $implicit: row }"
    ></ng-container>
  </sp-overview-card>
</ng-template>
```

#### Buttons

Buttons are defined as follows:

```html
<button mat-flat-button>
  optional icon: use <mat-icon></mat-icon> wrap the text in a span blog:
  <span>Text</span>
</button>
```

Always use `mat-flat-button` style.

There are different forms of buttons that we can use:

- Primary buttons are rendered when no other CSS classes are applied. Primary buttons serve to identify an action.
- Use `btn-secondary` for supporting navigation and toolbar actions such as Back, Save as template and Favorites. The legacy `mat-basic` class uses the same theme-tinted fill and transparent border.
- Use `btn-tertiary` for actions that repeat in rows or cards, including Edit on adapter fields and Start on pipeline cards. Use it for Cancel, Close and Documentation as well. These buttons stay transparent at rest.
- Use `btn-warn` for destructive actions. Use `class="btn-tertiary btn-warn"` for repeated actions such as Delete in a table row to preserve the error color.

Smaller buttons can be applied with the `small-button` css class. Use small buttons only in dense layouts.

#### Forms

Never use the Angular Material `mat-label` and floating labels.

To show form inputs, we can wrap a form element into a `sp-form-field` block:

```html
<sp-form-field [level]="2" [label]="Label" [description]="Description">
  form content
</sp-form-field>
```

To render smaller inputs in a dense layout, assign the CSS class `form-field-small`.

You can also define an optional tooltip which is shown above the label.

#### File uploads

Use `sp-file-drop` for a file picker with a large drag-and-drop target. Pass
translated instructions, a short file-type description and a browse-button label.
The component displays selected filenames below the target and emits
`filesSelected` for both picker selections and drops. Keep upload progress,
validation and actions in the feature dialog. Set `multiple` for multi-file uploads.

```html
<sp-file-drop
  accept=".csv,text/csv"
  [label]="'Drag and drop a CSV file here' | translate"
  [description]="'CSV files only' | translate"
  [browseLabel]="'Browse files' | translate"
  [fileNames]="selectedFileNames"
  (filesSelected)="onFilesSelected($event)"
></sp-file-drop>
```

#### Search Select

Use `sp-search-select` when users need to select one or more items from a searchable list, such as datasets, labels, sites, asset types, users, roles or groups.

For single-value filters that also accept typed values, provide `freeTextValue`, a function mapping text to the same item type as `items`. Typing updates the value immediately; clearing resets it. `searchTextFor` optionally returns searchable text for each item (for example username plus principal ID). Both hooks are optional; existing selection-only and multi-select behavior remains unchanged.

Keep data loading, persistence and feature-specific actions outside the component. For example, actions such as `Manage Labels` or refresh buttons should remain in the parent view, usually in the surrounding `sp-form-field` actions.

Single-select example:

```html
<sp-search-select
  [items]="availableMeasurements"
  [(value)]="selectedMeasurement"
  [placeholder]="'Search datasets' | translate"
>
</sp-search-select>
```

Multi-select example:

```html
<sp-search-select
  [items]="labels"
  [(value)]="selectedLabels"
  [multiple]="true"
  [placeholder]="'Add labels' | translate"
>
</sp-search-select>
```

The component keeps the selected value as the full object. It displays items by convention using `label`, `name`, `measureName`, `title`, `email`, `groupName`, `value`, `filename`, `assetName`, `_id` or `id`, and filters client-side by the displayed value.

Objects with a `color` property are rendered as small `sp-label` badges in both the selected value and the dropdown. This covers labels without adding label-specific inputs to the component:

```html
<sp-search-select
  [items]="labels"
  [(value)]="selectedLabels"
  [multiple]="true"
  [placeholder]="'Add labels' | translate"
>
</sp-search-select>
```

Use optional templates only when the default text or colored-label rendering is not enough:

```html
<sp-search-select
  [items]="users"
  [(value)]="selectedUsers"
  [multiple]="true"
  [placeholder]="'Add users' | translate"
>
  <ng-template spSearchSelectOption let-user>
    {{ user.email }} ({{ user.principalId }})
  </ng-template>

  <ng-template spSearchSelectChip let-user> {{ user.email }} </ng-template>
</sp-search-select>
```

Do not add feature-specific inputs such as label color keys, server-side search, action slots or custom comparison functions unless there is a concrete reusable need. Prefer the minimal API and keep feature behavior in the parent component.

#### Label

Use form labels to ensure a consistent layout of forms and labels.
In cases where the `sp-form-field` wrapper is not used, the label component can also be accessed directly:

```html
<sp-form-label [level]="2" [label]="Label" [description]="Description">
</sp-form-label>
```

#### Alert Banners

Alert banners are used to show error/info/warning/success messages.
Use it as follows:

```html
<sp-alert-banner type="info" [title]="Hello" [description]="World">
  Additional content
</sp-alert-banner>
```

Allowed types are `info`, `warning`, `error` and `success`.
You can also add additional content to the banner.

#### Progress bar

Use `sp-progress-bar` when real progress is available. Provide the current `value`, the `max` value, and optional title or item label text.

```html
<sp-progress-bar
  [title]="'Uploading CSV data' | translate"
  [ariaLabel]="'CSV import progress' | translate"
  [value]="processedRows"
  [max]="totalRows"
  [itemLabel]="'rows imported' | translate"
></sp-progress-bar>
```

#### Spinner

Use `sp-spinner` for indeterminate loading states where no real progress value is available. Prefer it over direct `mat-spinner` usage to keep loading indicators consistent.

```html
<sp-spinner [text]="'Loading assets' | translate" [diameter]="30"></sp-spinner>
```

For compact inline loading states, use a smaller diameter and row layout:

```html
<sp-spinner [diameter]="20" layout="row"></sp-spinner>
```

#### Tables

Standalone overview tables place controls on the page background by default.
Keep them aligned with the edges of the list or card grid. Column headings,
rows and pagination share one bordered surface in list and grouped views.
The card filter picker sits beside the other controls. Active filters get a chip row.

Use `toolbarPlacement="integrated"` for a table inside a dialog. Tables with
`[noBorder]="true"` or `[externalControls]="true"` already default to integrated
placement. Use `[noBorder]="true"` when the parent panel supplies the border and
`[noToolbarBorderTop]="true"` when it supplies the divider. An explicit
`toolbarPlacement="page"` overrides the embedded default.

For an embedded table with space in the section header, set `[externalControls]="true"`
and render the table's `controlsTemplate` with `ngTemplateOutlet` in the header.
This moves Favorites, search and view controls together. The table still owns
their state and keeps selection actions and active filter chips above the rows.

With `[showSelectionCheckboxes]="true"`, use the header checkbox in list and
grouped views to toggle the current page. Card view uses a secondary **Select
visible** button with the `select_all` icon to add the current page to the
selection. The selection count, tertiary **Clear selection** button with the
`deselect` icon and bulk actions apply across pages and filters. They appear
only while a selection exists.

Project custom filters and result counts into a single element with the
`tableToolbar` attribute inside `sp-table`. The table supplies spacing
and adds a divider in integrated mode. In a height-constrained flex column, add `class="sp-table-bounded"`
to `sp-table` to keep the toolbar and column headings visible while rows scroll.

For rendering tables, always use the `sp-table` component which comes with pre-defined features for paging, sorting and layout. For server-paged results, set `[showPaginator]="false"` and provide feature-specific pagination controls; this disables client-side pagination. Set `[rowsClickable]="true"` and handle `(rowClicked)` for row activation by click, Enter or Space; nested controls retain their own keyboard behavior.
For a native table with a flexible name column, put `sp-table-name-column` on
one data cell per row. Place the name in a span followed by an optional
`<small class="truncate">` with a tooltip for the full description. Long
identifiers wrap within the column.

Keep column headings on the same surface as the data rows. `sp-table` supplies
the semibold label, fine bottom divider and primary color for the sorted column
and arrow. Put `sp-table-column-filter` after the label for a separate funnel
button. The active filter retains its dot when the column is also sorted.

In most cases, table actions should be shown in a popup menu to ensure a clean UI.
Check the examples to see how to add table actions.

To filter a column, pass a `columnFilters` config and put an `sp-table-column-filter` button with the same column id into the header cell.
The type picks the editor: `text`, `enum` (value list with counts and search), `date` or `number`.
Values are read with the data source's `sortingDataAccessor` unless the config has a `value` function.
An `enum` value can be a list.
A row then matches if one of its values is selected.
Text columns offer "Is empty" only with `allowEmpty: true`, for values that can be missing.
Active filters show as chips below the toolbar.
The chip bar is hidden while no filter is active.
The card view has no headers, so it always shows the bar with "Add filter".
Set `tableId` to remember the filters of a table in local storage.

Setting `assetContextConfig` automatically adds the Asset Context filter, even without other column filters.
Sites, areas and assets refer to the model root. The ISA-95 type and inherited labels must match on the same linked node.
Multiple values within a category are alternatives. All selected categories must match.
The exclusive "Without asset assignment" option finds resources with no links of the configured type.

For tables of asset models, include `{columnId: 'assetContext', type: 'assetContext', label: 'Asset Context', value: row => row.assetId}` in `columnFilters`.
Use `assetElementId: true` if the accessor returns the model document ID.
When projecting `controlsTemplate` into a parent toolbar, use `assetContextButtonTemplate` alongside it to open the table's asset filter.
Pass all rows to the table so the name filter and asset context share one result count and reset action.
For a map or grid outside a table, use `<sp-asset-context-filter viewId="my-view" [rows]="assets" (filtered)="visibleAssets = $event" />`.
In a toolbar, give the filter a template reference such as `#context` and set `[externalChips]="true"`.
Place `<ng-container [ngTemplateOutlet]="context.filterBar()" />` below the toolbar to keep controls in place as chips wrap.
Keep the source list separate from the result. The asset context follows the user across tables, maps and grids on the same origin.
The shared store persists stable IDs and synchronizes browser tabs. A reset also clears the context for other views.
Direct asset views skip "Without asset assignment" without discarding it. Other column filters still belong to their table.
The view ID allows a previous view-specific context to be migrated on first use.

If a page loads column values later without replacing the data, it calls `refreshColumnFilters()` on the table so the filters see them.
Columns that already have their own filter, such as favourites with the favourites button, get no column filter.

```ts
readonly columnFilters: SpTableColumnFilterConfig<AdapterSummaryDto>[] = [
  { columnId: 'name', label: _('Name'), type: 'text' },
  { columnId: 'lastModified', label: _('Created'), type: 'date' },
];
```

```html
<sp-table [columnFilters]="columnFilters" tableId="adapters" ...>
  <ng-container matColumnDef="name">
    <th mat-header-cell mat-sort-header *matHeaderCellDef>
      {{ 'Name' | translate }}
      <sp-table-column-filter columnId="name"></sp-table-column-filter>
    </th>
    ...
  </ng-container>
</sp-table>
```

##### Checkbox range selection

`sp-table` supports Shift-click and Shift-Space range selection when
`showSelectionCheckboxes` is enabled. Arrow keys move checkbox focus; Shift+Arrow
extends the range, and Space toggles the focused checkbox. The last ordinary activation sets the anchor;
its checked state determines whether the range is selected or deselected. Ranges
follow rendered order on the current page, skip disabled items and reset the anchor
when the visible checkbox sequence changes.

Enabled in Adapter, Pipeline and Data Lake overviews, account/group assignments,
and application import/export checkbox lists.

For other lists, import `SpRangeSelectionDirective`, add `spRangeSelection` to the
container and `spRangeSelectionItem` to participating checkboxes. Leave header and
setting checkboxes unmarked. An optional stable `[spRangeSelection]` context also
resets the anchor when its value changes.

```html
<div [spRangeSelection]="items">
  @for (item of items; track item.id) {
  <mat-checkbox spRangeSelectionItem [(ngModel)]="item.selected">
    {{ item.name }}
  </mat-checkbox>
  }
</div>
```

### Localization & Internationalization (i18n)

Always prepare strings for translation:

```html
{{ 'XYZ' | translate }}
<my-component [label]="'ABC' | translate"></my-component>
```
