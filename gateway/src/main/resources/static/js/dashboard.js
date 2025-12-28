// API Configuration - All endpoints prefixed with /api
const API = {
    ROUTES: '/java/api/routes',
    BLACKLIST: '/java/api/blacklist',
    SECURITY: '/python/api/security',
    MODELS: '/python/api/models'
};

// DOM Elements - Tabs
const tabs = document.querySelectorAll('.tab');
const tabContents = document.querySelectorAll('.tab-content');

// DOM Elements - Threats
const threatsTable = document.getElementById('threatsTable');
const threatsTableBody = document.getElementById('threatsTableBody');
const threatsEmptyState = document.getElementById('threatsEmptyState');
const threatsLoadingState = document.getElementById('threatsLoadingState');
const refreshThreatsBtn = document.getElementById('refreshThreatsBtn');
const clearThreatsBtn = document.getElementById('clearThreatsBtn');
const threatsDetectedEl = document.getElementById('threatsDetected');
const safetyIndexEl = document.getElementById('safetyIndex');
const totalRequestsEl = document.getElementById('totalRequests');
const threatRateEl = document.getElementById('threatRate');

// DOM Elements - Models
const modelsTable = document.getElementById('modelsTable');
const modelsTableBody = document.getElementById('modelsTableBody');
const modelsEmptyState = document.getElementById('modelsEmptyState');
const modelsLoadingState = document.getElementById('modelsLoadingState');
const addModelForm = document.getElementById('addModelForm');
const toggleModelFormBtn = document.getElementById('toggleModelForm');
const cancelModelFormBtn = document.getElementById('cancelModelForm');
const refreshModelsBtn = document.getElementById('refreshModelsBtn');
const clearModelCacheBtn = document.getElementById('clearModelCacheBtn');
const totalModelsEl = document.getElementById('totalModels');
const activeModelsEl = document.getElementById('activeModels');
const cachedModelsEl = document.getElementById('cachedModels');

// DOM Elements - Routes
const routesTable = document.getElementById('routesTable');
const routesTableBody = document.getElementById('routesTableBody');
const routesEmptyState = document.getElementById('routesEmptyState');
const routesLoadingState = document.getElementById('routesLoadingState');
const addRouteForm = document.getElementById('addRouteForm');
const toggleRouteFormBtn = document.getElementById('toggleRouteForm');
const cancelRouteFormBtn = document.getElementById('cancelRouteForm');
const refreshRoutesBtn = document.getElementById('refreshRoutesBtn');
const totalRoutesEl = document.getElementById('totalRoutes');
const enabledRoutesEl = document.getElementById('enabledRoutes');
const disabledRoutesEl = document.getElementById('disabledRoutes');

// DOM Elements - Blacklist
const blacklistTable = document.getElementById('blacklistTable');
const blacklistTableBody = document.getElementById('blacklistTableBody');
const blacklistEmptyState = document.getElementById('blacklistEmptyState');
const blacklistLoadingState = document.getElementById('blacklistLoadingState');
const addIpForm = document.getElementById('addIpForm');
const refreshBlacklistBtn = document.getElementById('refreshBlacklistBtn');
const clearAllBtn = document.getElementById('clearAllBtn');
const totalBlacklistedEl = document.getElementById('totalBlacklisted');
const defaultTtlEl = document.getElementById('defaultTtl');

// Toast
const toast = document.getElementById('toast');

// Initialize Dashboard
document.addEventListener('DOMContentLoaded', () => {
    initializeTabs();
    loadThreats();
    loadSecurityStats();
    updateHealthStatus();

    // NO AUTO-REFRESH - Removed setInterval
});

// Tab Navigation
function initializeTabs() {
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const targetTab = tab.dataset.tab;
            switchTab(targetTab);
        });
    });
}

function switchTab(tabName) {
    tabs.forEach(t => t.classList.remove('active'));
    document.querySelector(`[data-tab="${tabName}"]`).classList.add('active');

    tabContents.forEach(c => c.classList.remove('active'));
    document.getElementById(`${tabName}-tab`).classList.add('active');

    if (tabName === 'threats') {
        loadThreats();
        loadSecurityStats();
    } else if (tabName === 'models') {
        loadModels();
        updateHealthStatus();
    } else if (tabName === 'routes') {
        loadRoutes();
    } else if (tabName === 'blacklist') {
        loadBlacklist();
    }
}

// ========================================
// THREAT MONITORING
// ========================================

refreshThreatsBtn.addEventListener('click', () => {
    loadThreats();
    loadSecurityStats();
    showToast('Threat data refreshed', 'success');
});

clearThreatsBtn.addEventListener('click', handleClearThreats);

async function loadThreats() {
    showLoadingState('threats');

    try {
        const response = await fetch(`${API.SECURITY}/threats`);

        if (!response.ok) throw new Error('Failed to load threats');

        const data = await response.json();
        renderThreatsTable(data.threats || []);
        hideLoadingState('threats');

    } catch (error) {
        console.error('Error loading threats:', error);
        hideLoadingState('threats');
    }
}

async function loadSecurityStats() {
    try {
        const response = await fetch(`${API.SECURITY}/stats`);

        if (!response.ok) throw new Error('Failed to load stats');

        const stats = await response.json();
        updateSecurityStats(stats);

    } catch (error) {
        console.error('Error loading security stats:', error);
    }
}

function updateSecurityStats(stats) {
    threatsDetectedEl.textContent = stats.malicious_count || 0;
    safetyIndexEl.textContent = `${stats.safety_index || 100}%`;
    totalRequestsEl.textContent = stats.total_requests || 0;
    threatRateEl.textContent = `${stats.threat_rate || 0}%`;
}

function renderThreatsTable(threats) {
    threatsTableBody.innerHTML = '';

    if (!threats || threats.length === 0) {
        threatsTable.classList.add('hide');
        threatsEmptyState.classList.add('show');
        return;
    }

    threatsTable.classList.remove('hide');
    threatsEmptyState.classList.remove('show');

    threats.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

    threats.forEach(threat => {
        const row = document.createElement('tr');
        row.className = 'threat-row';

        const timestamp = new Date(threat.timestamp).toLocaleString();
        const threatTypeClass = threat.threat_type.includes('SQL') ? 'badge-sql' : 'badge-prompt';

        row.innerHTML = `
            <td><span class="timestamp">${escapeHtml(timestamp)}</span></td>
            <td><span class="ip-address">${escapeHtml(threat.ip)}</span></td>
            <td><span class="badge badge-method">${escapeHtml(threat.method)}</span></td>
            <td><span class="route-uri" title="${escapeHtml(threat.url)}">${escapeHtml(threat.url)}</span></td>
            <td><span class="badge ${threatTypeClass}">${escapeHtml(threat.threat_type)}</span></td>
            <td><span class="badge badge-confidence">${threat.confidence}%</span></td>
            <td><code class="payload-preview">${escapeHtml(threat.payload_preview)}</code></td>
        `;

        threatsTableBody.appendChild(row);
    });
}

async function handleClearThreats() {
    if (!confirm('Are you sure you want to clear all threat logs? This cannot be undone.')) {
        return;
    }

    try {
        const response = await fetch(`${API.SECURITY}/threats/clear`, {
            method: 'DELETE'
        });

        if (!response.ok) throw new Error('Failed to clear threats');

        showToast('Threat logs cleared successfully', 'success');
        loadThreats();

    } catch (error) {
        console.error('Error clearing threats:', error);
        showToast('Failed to clear threat logs', 'error');
    }
}

// ========================================
// AI MODELS MANAGEMENT
// ========================================

toggleModelFormBtn.addEventListener('click', toggleModelForm);
cancelModelFormBtn.addEventListener('click', hideModelForm);
addModelForm.addEventListener('submit', handleAddModel);
refreshModelsBtn.addEventListener('click', () => {
    loadModels();
    updateHealthStatus();
    showToast('Models refreshed', 'success');
});
clearModelCacheBtn.addEventListener('click', handleClearModelCache);

function toggleModelForm() {
    const isHidden = addModelForm.style.display === 'none';
    addModelForm.style.display = isHidden ? 'grid' : 'none';
    toggleModelFormBtn.innerHTML = isHidden
        ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M6 18L18 6M6 6l12 12"/></svg> Hide Form'
        : '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M12 5v14m-7-7h14"/></svg> Show Form';
}

function hideModelForm() {
    addModelForm.style.display = 'none';
    addModelForm.reset();
    toggleModelFormBtn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M12 5v14m-7-7h14"/></svg> Show Form';
}

async function loadModels() {
    showLoadingState('models');

    try {
        const response = await fetch(API.MODELS);

        if (!response.ok) throw new Error('Failed to load models');

        const data = await response.json();
        updateModelStats(data.models || []);
        renderModelsTable(data.models || []);
        hideLoadingState('models');

    } catch (error) {
        console.error('Error loading models:', error);
        hideLoadingState('models');
        showToast('Failed to load models', 'error');
    }
}

async function updateHealthStatus() {
    try {
        const response = await fetch(`${API.SECURITY}/health`);

        if (!response.ok) return;

        const health = await response.json();
        if (cachedModelsEl) {
            cachedModelsEl.textContent = health.cached_models || 0;
        }

    } catch (error) {
        console.error('Error loading health status:', error);
    }
}

function updateModelStats(models) {
    const activeCount = models.filter(m => m.enabled).length;
    totalModelsEl.textContent = models.length;
    activeModelsEl.textContent = activeCount;
}

function renderModelsTable(models) {
    modelsTableBody.innerHTML = '';

    if (!models || models.length === 0) {
        modelsTable.classList.add('hide');
        modelsEmptyState.classList.add('show');
        return;
    }

    modelsTable.classList.remove('hide');
    modelsEmptyState.classList.remove('show');

    models.forEach(model => {
        const row = document.createElement('tr');

        row.innerHTML = `
            <td><strong>${escapeHtml(model.name)}</strong>
                ${model.description ? `<br><small class="text-secondary">${escapeHtml(model.description)}</small>` : ''}
            </td>
            <td><code class="model-path">${escapeHtml(model.model_path)}</code></td>
            <td><span class="badge badge-info">${escapeHtml(model.task_type)}</span></td>
            <td><span class="badge badge-threshold">${model.threshold}</span></td>
            <td><code>${escapeHtml(model.malicious_label)}</code></td>
            <td>
                <span class="badge ${model.enabled ? 'badge-enabled' : 'badge-disabled'}">
                    ${model.enabled ? 'Active' : 'Disabled'}
                </span>
            </td>
            <td>
                <button class="btn btn-warning btn-small" onclick="toggleModelStatus('${escapeHtml(model.id)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M21 12a9 9 0 11-18 0 9 9 0 0118 0z"/>
                        <path d="M9 10a1 1 0 011-1h4a1 1 0 011 1v4a1 1 0 01-1 1h-4a1 1 0 01-1-1v-4z"/>
                    </svg>
                    Toggle
                </button>
                <button class="btn btn-info btn-small" onclick="editModel('${escapeHtml(model.id)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M11 4H4a2 2 0 00-2 2v14a2 2 0 002 2h14a2 2 0 002-2v-7"/>
                        <path d="M18.5 2.5a2.121 2.121 0 013 3L12 15l-4 1 1-4 9.5-9.5z"/>
                    </svg>
                    Edit
                </button>
                <button class="btn btn-danger btn-small" onclick="deleteModel('${escapeHtml(model.id)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
                    </svg>
                    Delete
                </button>
            </td>
        `;

        modelsTableBody.appendChild(row);
    });
}

async function handleAddModel(e) {
    e.preventDefault();

    const modelId = document.getElementById('modelId').value.trim();
    const name = document.getElementById('modelName').value.trim();
    const modelPath = document.getElementById('modelPath').value.trim();
    const taskType = document.getElementById('taskType').value.trim();
    const threshold = parseFloat(document.getElementById('threshold').value);
    const maliciousLabel = document.getElementById('maliciousLabel').value.trim();
    const description = document.getElementById('modelDescription').value.trim();

    const model = {
        id: modelId,
        name: name,
        model_path: modelPath,
        task_type: taskType,
        threshold: threshold,
        malicious_label: maliciousLabel,
        description: description,
        enabled: true
    };

    try {
        const response = await fetch(API.MODELS, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(model)
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to add model');

        showToast(`Model "${name}" added successfully`, 'success');
        hideModelForm();
        loadModels();

    } catch (error) {
        console.error('Error adding model:', error);
        showToast(error.message, 'error');
    }
}

async function toggleModelStatus(modelId) {
    try {
        const response = await fetch(`${API.MODELS}/${encodeURIComponent(modelId)}/toggle`, {
            method: 'PATCH'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to toggle model');

        showToast(`Model toggled successfully`, 'success');
        loadModels();

    } catch (error) {
        console.error('Error toggling model:', error);
        showToast(error.message, 'error');
    }
}

async function editModel(modelId) {
    try {
        const response = await fetch(`${API.MODELS}/${encodeURIComponent(modelId)}`);

        if (!response.ok) throw new Error('Failed to fetch model');

        const model = await response.json();

        // Populate form with model data
        document.getElementById('modelId').value = model.id;
        document.getElementById('modelId').disabled = true;
        document.getElementById('modelName').value = model.name;
        document.getElementById('modelPath').value = model.model_path;
        document.getElementById('taskType').value = model.task_type;
        document.getElementById('threshold').value = model.threshold;
        document.getElementById('maliciousLabel').value = model.malicious_label;
        document.getElementById('modelDescription').value = model.description || '';
        
        // Show form
        addModelForm.style.display = 'grid';
        toggleModelFormBtn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M6 18L18 6M6 6l12 12"/></svg> Hide Form';
        
        // Change form submit to update instead of create
        addModelForm.onsubmit = async (e) => {
            e.preventDefault();
            await handleUpdateModel(modelId);
        };
        
        showToast('Edit mode: Update the fields and submit', 'info');
        
    } catch (error) {
        console.error('Error loading model for edit:', error);
        showToast(error.message, 'error');
    }
}

async function handleUpdateModel(modelId) {
    const name = document.getElementById('modelName').value.trim();
    const modelPath = document.getElementById('modelPath').value.trim();
    const taskType = document.getElementById('taskType').value.trim();
    const threshold = parseFloat(document.getElementById('threshold').value);
    const maliciousLabel = document.getElementById('maliciousLabel').value.trim();
    const description = document.getElementById('modelDescription').value.trim();

    const model = {
        name: name,
        model_path: modelPath,
        task_type: taskType,
        threshold: threshold,
        malicious_label: maliciousLabel,
        description: description
    };

    try {
        const response = await fetch(`${API.MODELS}/${encodeURIComponent(modelId)}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(model)
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to update model');

        showToast(`Model "${name}" updated successfully`, 'success');
        
        // Reset form
        document.getElementById('modelId').disabled = false;
        addModelForm.onsubmit = handleAddModel;
        hideModelForm();
        loadModels();

    } catch (error) {
        console.error('Error updating model:', error);
        showToast(error.message, 'error');
    }
}

async function deleteModel(modelId) {
    if (!confirm(`Are you sure you want to delete model "${modelId}"? This cannot be undone.`)) return;

    try {
        const response = await fetch(`${API.MODELS}/${encodeURIComponent(modelId)}`, {
            method: 'DELETE'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to delete model');

        showToast(`Model deleted successfully`, 'success');
        loadModels();

    } catch (error) {
        console.error('Error deleting model:', error);
        showToast(error.message, 'error');
    }
}

async function handleClearModelCache() {
    if (!confirm('Clear all cached models from memory? Models will be reloaded on next request.')) {
        return;
    }

    try {
        const response = await fetch(`${API.MODELS}/cache/clear`, {
            method: 'POST'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to clear cache');

        showToast('Model cache cleared successfully', 'success');
        updateHealthStatus();

    } catch (error) {
        console.error('Error clearing cache:', error);
        showToast(error.message, 'error');
    }
}

// ========================================
// ROUTES MANAGEMENT
// ========================================

toggleRouteFormBtn.addEventListener('click', toggleRouteForm);
cancelRouteFormBtn.addEventListener('click', hideRouteForm);
addRouteForm.addEventListener('submit', handleAddRoute);
refreshRoutesBtn.addEventListener('click', () => {
    loadRoutes();
    showToast('Routes refreshed', 'success');
});

function toggleRouteForm() {
    const isHidden = addRouteForm.style.display === 'none';
    addRouteForm.style.display = isHidden ? 'grid' : 'none';
    toggleRouteFormBtn.innerHTML = isHidden
        ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M6 18L18 6M6 6l12 12"/></svg> Hide Form'
        : '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M12 5v14m-7-7h14"/></svg> Show Form';
}

function hideRouteForm() {
    addRouteForm.style.display = 'none';
    addRouteForm.reset();
    toggleRouteFormBtn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M12 5v14m-7-7h14"/></svg> Show Form';
}

async function loadRoutes() {
    showLoadingState('routes');

    try {
        const [routesRes, statsRes] = await Promise.all([
            fetch(API.ROUTES),
            fetch(`${API.ROUTES}/stats`)
        ]);

        if (!routesRes.ok) throw new Error('Failed to load routes');
        if (!statsRes.ok) throw new Error('Failed to load stats');

        const routes = await routesRes.json();
        const stats = await statsRes.json();

        updateRouteStats(stats);
        renderRoutesTable(routes);
        hideLoadingState('routes');

    } catch (error) {
        console.error('Error loading routes:', error);
        hideLoadingState('routes');
        showToast('Failed to load routes', 'error');
    }
}

function updateRouteStats(stats) {
    totalRoutesEl.textContent = stats.totalRoutes || 0;
    enabledRoutesEl.textContent = stats.enabledRoutes || 0;
    disabledRoutesEl.textContent = stats.disabledRoutes || 0;
}

function renderRoutesTable(routes) {
    routesTableBody.innerHTML = '';

    if (!routes || routes.length === 0) {
        routesTable.classList.add('hide');
        routesEmptyState.classList.add('show');
        return;
    }

    routesTable.classList.remove('hide');
    routesEmptyState.classList.remove('show');

    routes.forEach(route => {
        const row = document.createElement('tr');

        const predicatesHtml = route.predicates && route.predicates.length > 0
            ? route.predicates.map(p => `<span class="predicate-item">${escapeHtml(p)}</span>`).join(' ')
            : '<span class="text-secondary">None</span>';

        const filtersHtml = route.filters && route.filters.length > 0
            ? route.filters.map(f => `<span class="filter-item">${escapeHtml(f)}</span>`).join(' ')
            : '<span class="text-secondary">None</span>';

        row.innerHTML = `
            <td><span class="route-id">${escapeHtml(route.id)}</span></td>
            <td><span class="route-uri" title="${escapeHtml(route.uri)}">${escapeHtml(route.uri)}</span></td>
            <td>${predicatesHtml}</td>
            <td>${filtersHtml}</td>
            <td>
                <span class="badge ${route.enabled ? 'badge-enabled' : 'badge-disabled'}">
                    ${route.enabled ? 'Enabled' : 'Disabled'}
                </span>
            </td>
            <td>
                <button class="btn btn-warning btn-small" onclick="toggleRouteStatus('${escapeHtml(route.id)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M21 12a9 9 0 11-18 0 9 9 0 0118 0z"/>
                        <path d="M9 10a1 1 0 011-1h4a1 1 0 011 1v4a1 1 0 01-1 1h-4a1 1 0 01-1-1v-4z"/>
                    </svg>
                    Toggle
                </button>
                <button class="btn btn-danger btn-small" onclick="deleteRoute('${escapeHtml(route.id)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
                    </svg>
                    Delete
                </button>
            </td>
        `;

        routesTableBody.appendChild(row);
    });
}

async function handleAddRoute(e) {
    e.preventDefault();

    const routeId = document.getElementById('routeId').value.trim();
    const uri = document.getElementById('routeUri').value.trim();
    const path = document.getElementById('routePath').value.trim();
    const method = document.getElementById('routeMethod').value.trim();
    const stripPrefix = document.getElementById('routeStripPrefix').value.trim();
    const order = document.getElementById('routeOrder').value.trim();

    const predicates = [`Path=${path}`];
    if (method) predicates.push(`Method=${method}`);

    const filters = [];
    if (stripPrefix) filters.push(`StripPrefix=${stripPrefix}`);

    const route = {
        id: routeId,
        uri: uri,
        predicates: predicates,
        filters: filters,
        order: parseInt(order) || 0,
        enabled: true
    };

    try {
        const response = await fetch(API.ROUTES, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(route)
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to add route');

        showToast(`Route "${routeId}" added successfully`, 'success');
        hideRouteForm();
        loadRoutes();

    } catch (error) {
        console.error('Error adding route:', error);
        showToast(error.message, 'error');
    }
}

async function toggleRouteStatus(routeId) {
    try {
        const response = await fetch(`${API.ROUTES}/${encodeURIComponent(routeId)}/toggle`, {
            method: 'PATCH'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to toggle route');

        showToast(`Route "${routeId}" toggled`, 'success');
        loadRoutes();

    } catch (error) {
        console.error('Error toggling route:', error);
        showToast(error.message, 'error');
    }
}

async function deleteRoute(routeId) {
    if (!confirm(`Are you sure you want to delete route "${routeId}"?`)) return;

    try {
        const response = await fetch(`${API.ROUTES}/${encodeURIComponent(routeId)}`, {
            method: 'DELETE'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to delete route');

        showToast(`Route "${routeId}" deleted`, 'success');
        loadRoutes();

    } catch (error) {
        console.error('Error deleting route:', error);
        showToast(error.message, 'error');
    }
}

// ========================================
// BLACKLIST MANAGEMENT
// ========================================

addIpForm.addEventListener('submit', handleAddIp);
refreshBlacklistBtn.addEventListener('click', () => {
    loadBlacklist();
    showToast('Blacklist refreshed', 'success');
});
clearAllBtn.addEventListener('click', handleClearAll);

async function loadBlacklist() {
    showLoadingState('blacklist');

    try {
        const [ipsRes, statsRes] = await Promise.all([
            fetch(API.BLACKLIST),
            fetch(`${API.BLACKLIST}/stats`)
        ]);

        if (!ipsRes.ok) throw new Error('Failed to load blacklist');
        if (!statsRes.ok) throw new Error('Failed to load stats');

        const ips = await ipsRes.json();
        const stats = await statsRes.json();

        updateBlacklistStats(stats);
        renderBlacklistTable(ips);
        hideLoadingState('blacklist');

    } catch (error) {
        console.error('Error loading blacklist:', error);
        hideLoadingState('blacklist');
        showToast('Failed to load blacklist', 'error');
    }
}

function updateBlacklistStats(stats) {
    totalBlacklistedEl.textContent = stats.totalBlacklisted || 0;
    defaultTtlEl.textContent = stats.defaultTtl ? `${stats.defaultTtl}s` : '3600s';
}

function renderBlacklistTable(ips) {
    blacklistTableBody.innerHTML = '';

    if (!ips || ips.length === 0) {
        blacklistTable.classList.add('hide');
        blacklistEmptyState.classList.add('show');
        return;
    }

    blacklistTable.classList.remove('hide');
    blacklistEmptyState.classList.remove('show');

    ips.sort((a, b) => b.ttl - a.ttl);

    ips.forEach(ipData => {
        const row = document.createElement('tr');

        row.innerHTML = `
            <td><span class="ip-address">${escapeHtml(ipData.ip)}</span></td>
            <td><span class="badge badge-ttl">${ipData.ttl}s</span></td>
            <td><span class="badge badge-expires">${escapeHtml(ipData.expiresIn)}</span></td>
            <td>
                <button class="btn btn-success btn-small" onclick="removeFromBlacklist('${escapeHtml(ipData.ip)}')">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor">
                        <path d="M5 13l4 4L19 7"/>
                    </svg>
                    Unblock
                </button>
            </td>
        `;

        blacklistTableBody.appendChild(row);
    });
}

async function handleAddIp(e) {
    e.preventDefault();

    const ip = document.getElementById('ipAddress').value.trim();
    const ttl = document.getElementById('ttl').value.trim();

    if (!ip) {
        showToast('Please enter an IP address', 'error');
        return;
    }

    if (!isValidIp(ip)) {
        showToast('Invalid IP address format', 'error');
        return;
    }

    try {
        const payload = { ip };
        if (ttl) payload.ttl = ttl;

        const response = await fetch(API.BLACKLIST, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to add IP');

        showToast(`IP ${ip} added to blacklist`, 'success');
        addIpForm.reset();
        loadBlacklist();

    } catch (error) {
        console.error('Error adding IP:', error);
        showToast(error.message, 'error');
    }
}

async function removeFromBlacklist(ip) {
    if (!confirm(`Are you sure you want to unblock ${ip}?`)) return;

    try {
        const response = await fetch(`${API.BLACKLIST}/${encodeURIComponent(ip)}`, {
            method: 'DELETE'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to remove IP');

        showToast(`IP ${ip} removed from blacklist`, 'success');
        loadBlacklist();

    } catch (error) {
        console.error('Error removing IP:', error);
        showToast(error.message, 'error');
    }
}

async function handleClearAll() {
    if (!confirm('Are you sure you want to remove ALL IPs from the blacklist? This cannot be undone.')) {
        return;
    }

    try {
        const response = await fetch(API.BLACKLIST, {
            method: 'DELETE'
        });

        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Failed to clear blacklist');

        showToast(`Blacklist cleared: ${data.removedCount} IPs removed`, 'success');
        loadBlacklist();

    } catch (error) {
        console.error('Error clearing blacklist:', error);
        showToast(error.message, 'error');
    }
}

// ========================================
// UTILITY FUNCTIONS
// ========================================

function showLoadingState(type) {
    if (type === 'threats') {
        threatsLoadingState.classList.add('show');
        threatsTable.classList.add('hide');
        threatsEmptyState.classList.remove('show');
    } else if (type === 'models') {
        modelsLoadingState.classList.add('show');
        modelsTable.classList.add('hide');
        modelsEmptyState.classList.remove('show');
    } else if (type === 'routes') {
        routesLoadingState.classList.add('show');
        routesTable.classList.add('hide');
        routesEmptyState.classList.remove('show');
    } else if (type === 'blacklist') {
        blacklistLoadingState.classList.add('show');
        blacklistTable.classList.add('hide');
        blacklistEmptyState.classList.remove('show');
    }
}

function hideLoadingState(type) {
    if (type === 'threats') {
        threatsLoadingState.classList.remove('show');
    } else if (type === 'models') {
        modelsLoadingState.classList.remove('show');
    } else if (type === 'routes') {
        routesLoadingState.classList.remove('show');
    } else if (type === 'blacklist') {
        blacklistLoadingState.classList.remove('show');
    }
}

function showToast(message, type = 'success') {
    toast.textContent = message;
    toast.className = `toast ${type} show`;

    setTimeout(() => {
        toast.classList.remove('show');
    }, 3000);
}

function isValidIp(ip) {
    const ipv4Pattern = /^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$/;
    const ipv6Pattern = /^([0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}$/;
    return ipv4Pattern.test(ip) || ipv6Pattern.test(ip);
}

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

// Make functions globally available
window.toggleRouteStatus = toggleRouteStatus;
window.deleteRoute = deleteRoute;
window.removeFromBlacklist = removeFromBlacklist;
window.toggleModelStatus = toggleModelStatus;
window.editModel = editModel;
window.deleteModel = deleteModel;