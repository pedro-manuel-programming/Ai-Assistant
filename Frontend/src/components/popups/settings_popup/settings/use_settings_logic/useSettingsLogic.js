import { useEffect, useState } from "react";

export default function useSettingsLogic({
  api,
  email,
  userId,
  userData,
  onClose,
  initialPanel = "user",
  profileSettingsId,
}) {
  const [panel, setPanel] = useState(initialPanel);
  const [mcps, setMcps] = useState([]);
  const [tools, setTools] = useState([]);
  const [selectedMcpId, setSelectedMcpId] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [statuses, setStatuses] = useState({});
  const [actionId, setActionId] = useState(null);
  const [openMenuId, setOpenMenuId] = useState(null);
  const [toolSearch, setToolSearch] = useState("");
  const [toolFilter, setToolFilter] = useState("all");
  const [defaultToolSearch, setDefaultToolSearch] = useState("");
  const [defaultToolFilter, setDefaultToolFilter] = useState("all");
  const [toolListSearch, setToolListSearch] = useState("");
  const [editingTool, setEditingTool] = useState(null);
  const [toolName, setToolName] = useState("");
  const [toolPermission, setToolPermission] = useState("ASK");
  const [toolSaving, setToolSaving] = useState(false);
  const [toolError, setToolError] = useState("");
  const [form, setForm] = useState({
    name: "",
    type: "local",
    builder: "npx",
    args: "",
    envText: "",
    url: "",
    transport: "AUTO",
    advanced: false,
    auth: "NONE",
    token: "",
    header: "X-API-Key",
    value: "",
  });
  const [formError, setFormError] = useState("");
  const [formSaving, setFormSaving] = useState(false);
  const [defaultMcps, setDefaultMcps] = useState([]);
  const [isDefaultProfile, setIsDefaultProfile] = useState(true);
  const [nativeTools, setNativeTools] = useState([]);
  const [selectedNativeTool, setSelectedNativeTool] = useState(null);

  const getProfileId = () => profileSettingsId || userData.getDefaultLabId();

  useEffect(() => {
    const closeOnEscape = (event) => event.key === "Escape" && onClose();
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [onClose]);

  useEffect(() => {
    if (panel !== "tools" && panel !== "native-tools") return undefined;
    let active = true;
    const loadMcpData = async () => {
      setLoading(true);
      setError("");
      try {
        const profiles = await api.profileSettings.findAll(userId);
        const defaultProfile = profiles.find(
          (profile) => profile.name?.toLowerCase() === "default",
        );
        const targetProfileId = getProfileId();
        if (active)
          setIsDefaultProfile(
            !defaultProfile || defaultProfile.id === targetProfileId,
          );
        const [nextMcps, nextStatuses, availableMcps, nextNativeTools] = await Promise.all([
          api.profileMcps.findAll(userId, targetProfileId),
          api.runtimeMcps.getStatuses(email),
          defaultProfile && defaultProfile.id !== targetProfileId
              ? api.profileMcps.findAll(userId, defaultProfile.id)
            : Promise.resolve([]),
          api.nativeTools.findAll(userId, targetProfileId),
        ]);
        if (active) {
          setMcps(nextMcps);
          setStatuses(
            Object.fromEntries(
              nextStatuses.map((status) => [status.mcpId, status]),
            ),
          );
          setDefaultMcps(
            availableMcps.filter(
              (defaultMcp) => !nextMcps.some((mcp) => mcp.id === defaultMcp.id),
            ),
          );
          setNativeTools(nextNativeTools);
        }
      } catch (cause) {
        if (active) setError(cause.message);
      } finally {
        if (active) setLoading(false);
      }
    };
    void loadMcpData();
    return () => {
      active = false;
    };
  }, [api, email, panel, profileSettingsId, userData, userId]);

  const selectMcp = async (mcp) => {
    setSelectedNativeTool(null);
    setSelectedMcpId(mcp.id);
    setLoading(true);
    setError("");
    try {
      setTools(await api.profileMcps.findTools(userId, getProfileId(), mcp.id));
    } catch (cause) {
      setTools([]);
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  };
  const selectNativeTool = (tool) => {
    setSelectedMcpId(null);
    setSelectedNativeTool(tool);
  };
  const updateNativeToolParameter = async (tool, parameter, value) => {
    const updated = await api.nativeTools.updateParameter(
      userId,
      getProfileId(),
      tool.id,
      parameter.id,
      value,
    );
    setNativeTools((current) => current.map((candidate) => candidate.id === tool.id
      ? {
          ...candidate,
          parameters: candidate.parameters.map((item) => item.id === updated.id ? updated : item),
        }
      : candidate));
    return updated;
  };
  const toggleLocalMcp = async (mcp) => {
    setActionId(mcp.id);
    try {
      const running = ["READY", "STARTING"].includes(statuses[mcp.id]?.status);
      if (running) await api.runtimeMcps.stop(email, mcp.name);
      else await api.runtimeMcps.start(email, mcp.name);
      const next = await api.runtimeMcps.getStatuses(email);
      setStatuses(
        Object.fromEntries(next.map((status) => [status.mcpId, status])),
      );
    } catch (cause) {
      setError(cause.message);
    } finally {
      setActionId(null);
    }
  };
  const deleteMcp = async (mcp) => {
    try {
      await api.profileMcps.delete(userId, getProfileId(), mcp.id);
      setMcps((current) => current.filter((item) => item.id !== mcp.id));
      if (!isDefaultProfile)
        setDefaultMcps((current) =>
          current.some((item) => item.id === mcp.id)
            ? current
            : [...current, mcp],
        );
      setOpenMenuId(null);
    } catch (cause) {
      setError(cause.message);
    }
  };
  const addDefaultMcp = async (mcp) => {
    try {
      await api.profileMcps.assign(userId, getProfileId(), mcp.id);
      setMcps((current) => [...current, mcp]);
      setDefaultMcps((current) => current.filter((item) => item.id !== mcp.id));
    } catch (cause) {
      setError(cause.message);
    }
  };
  const editTool = (tool) => {
    setEditingTool(tool);
    setToolName(tool?.name || "");
    setToolPermission(tool?.permission || "ASK");
    setToolError("");
  };
  const saveTool = async (event) => {
    event.preventDefault();
    setToolSaving(true);
    setToolError("");
    try {
      const updated = await api.profileMcps.updateTool(
        userId,
        getProfileId(),
        selectedMcpId,
        editingTool.id,
        { name: toolName, permission: toolPermission },
      );
      setTools((current) =>
        current.map((tool) => (tool.id === updated.id ? updated : tool)),
      );
      setEditingTool(null);
    } catch (cause) {
      setToolError(cause.message);
    } finally {
      setToolSaving(false);
    }
  };
  const registerMcp = async (event) => {
    event.preventDefault();
    setFormSaving(true);
    setFormError("");
    try {
      const headers =
        form.auth === "BEARER"
          ? { Authorization: `Bearer ${form.token}` }
          : form.auth === "API_KEY"
            ? { [form.header]: form.value }
            : {};
      let args;
      if (form.type === "local") {
        const env = {};
        for (const line of form.envText.split("\n")) {
          const value = line.trim();
          if (!value) continue;
          const separator = value.indexOf("=");
          if (separator <= 0) throw new Error(`Invalid environment variable: ${value}`);
          env[value.slice(0, separator).trim()] = value.slice(separator + 1);
        }
        args = { builder: form.builder, args: form.args, env };
      } else {
        args = { url: form.url, transport: form.transport, headers };
      }
      await api.profileMcps.validate(userId, getProfileId(), {
        name: form.name,
        type: form.type,
        arguments: args,
      });
      await api.profileMcps.create(userId, getProfileId(), {
        name: form.name,
        type: form.type,
        arguments: args,
        loadPolicy: "LAZY",
        enabled: true,
        restartOnFailure: false,
        environment: form.type === "local" ? "LOCAL" : "RESTRICTED",
      });
      setPanel("tools");
    } catch (cause) {
      setFormError(cause.message);
    } finally {
      setFormSaving(false);
    }
  };
  const updateForm = (key) => (input) =>
    setForm((current) => ({
      ...current,
      [key]: typeof input === "string" ? input : input.target.value,
    }));
  const formValues = {
    mcpName: form.name,
    mcpType: form.type,
    mcpBuilder: form.builder,
    mcpArgs: form.args,
    mcpEnvText: form.envText,
    mcpUrl: form.url,
    advancedOpen: form.advanced,
    mcpTransport: form.transport,
    authMethod: form.auth,
    authToken: form.token,
    authHeaderName: form.header,
    authHeaderValue: form.value,
    mcpFormError: formError,
    mcpSaving: formSaving,
  };
  const formSetters = {
    setMcpName: updateForm("name"),
    setMcpType: updateForm("type"),
    setMcpBuilder: updateForm("builder"),
    setMcpArgs: updateForm("args"),
    setMcpEnvText: updateForm("envText"),
    setMcpUrl: updateForm("url"),
    setAdvancedOpen: (value) =>
      setForm((current) => ({
        ...current,
        advanced: typeof value === "function" ? value(current.advanced) : value,
      })),
    setMcpTransport: updateForm("transport"),
    setAuthMethod: updateForm("auth"),
    setAuthToken: updateForm("token"),
    setAuthHeaderName: updateForm("header"),
    setAuthHeaderValue: updateForm("value"),
  };

  return {
    panel,
    setPanel,
    mcps,
    tools,
    setTools,
    selectedMcpId,
    setSelectedMcpId,
    nativeTools,
    selectedNativeTool,
    selectNativeTool,
    updateNativeToolParameter,
    loading,
    error,
    toolsLoading: loading,
    toolsError: error,
    statuses,
    mcpStatuses: statuses,
    actionId,
    mcpActionId: actionId,
    openMenuId,
    openMcpMenuId: openMenuId,
    setOpenMenuId,
    setOpenMcpMenuId: setOpenMenuId,
    toolSearch,
    setToolSearch,
    toolFilter,
    setToolFilter,
    defaultToolSearch,
    setDefaultToolSearch,
    defaultToolFilter,
    setDefaultToolFilter,
    defaultMcps,
    isDefaultProfile,
    toolListSearch,
    setToolListSearch,
    editingTool,
    toolName,
    toolEditName: toolName,
    setToolName,
    setToolEditName: setToolName,
    toolPermission,
    toolEditPermission: toolPermission,
    setToolPermission,
    setToolEditPermission: setToolPermission,
    toolSaving,
    toolEditSaving: toolSaving,
    toolError,
    toolEditError: toolError,
    formValues,
    formSetters,
    selectMcp,
    toggleLocalMcp,
    deleteMcp,
    addDefaultMcp,
    editTool,
    saveTool,
    onSaveTool: saveTool,
    registerMcp,
  };
}
