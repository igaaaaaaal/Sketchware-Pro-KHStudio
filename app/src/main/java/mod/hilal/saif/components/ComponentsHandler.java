package mod.hilal.saif.components;

import static mod.hilal.saif.events.EventsHandler.capitalize;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Pair;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.besome.sketch.beans.ComponentBean;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import a.a.a.Lx;
import mod.hey.studios.util.Helper;
import mod.jbk.util.OldResourceIdMapper;
import pro.sketchware.R;
import pro.sketchware.SketchApplication;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;
//responsible code :
//ComponentBean == sketchware / beans √
//Manage components == agus /component √
//Manage events components == agus/editor/event √
//TypeVarComponent == agus / lib √
//TypeClassComponent == agus/lib √
//importClass== dev.aldi.sayuti.editor.manage

public class ComponentsHandler {

    private static ArrayList<HashMap<String, Object>> cachedCustomComponents = readCustomComponents();

    /**
     * This is a utility class, don't instantiate it
     */
    private ComponentsHandler() {
    }

    /**
     * Called at {@link ComponentBean#getComponentTypeByTypeName(String)}.
     */
    //√ give typeName and return id
    public static int id(String name) {
        if (name.equals("AsyncTask")) {
            return 36;
        }
        if (name.equals("ClipboardManager")) {
            return 37;
        }
        if (name.equals("DownloadManager")) {
            return 38;
        }
        if (name.equals("Snackbar")) {
            return 39;
        }
        if (name.equals("ConnectivityManager")) {
            return 40;
        }
        if (name.equals("BatteryManager")) {
            return 41;
        }
        if (name.equals("AudioManager")) {
            return 42;
        }
        if (name.equals("ShareManager")) {
            return 43;
        }
        if (name.equals("ScreenManager")) {
            return 44;
        }
        if (name.equals("DeviceInfo")) {
            return 45;
        }
        if (name.equals("Flashlight")) {
            return 46;
        }
        if (name.equals("TextEncoder")) {
            return 47;
        }
        if (name.equals("AppInfo")) {
            return 48;
        }
        if (name.equals("BrowserManager")) {
            return 49;
        }
        if (name.equals("PhoneHelper")) {
            return 50;
        }
        if (name.equals("StorageInfo")) {
            return 51;
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object typeName = component.get("typeName");

                if (typeName instanceof String) {
                    if (name.equals(typeName)) {
                        Object id = component.get("id");

                        if (id instanceof String) {
                            try {
                                return Integer.parseInt((String) id);
                            } catch (NumberFormatException e) {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return -1;
    }

    /**
     * Called at {@link ComponentBean#getComponentTypeName(int)}.
     */
    // √ give id and return typeName
    public static String typeName(int id) {
        if (id == 36) {
            return "AsyncTask";
        }
        if (id == 37) {
            return "ClipboardManager";
        }
        if (id == 38) {
            return "DownloadManager";
        }
        if (id == 39) {
            return "Snackbar";
        }
        if (id == 40) {
            return "ConnectivityManager";
        }
        if (id == 41) {
            return "BatteryManager";
        }
        if (id == 42) {
            return "AudioManager";
        }
        if (id == 43) {
            return "ShareManager";
        }
        if (id == 44) {
            return "ScreenManager";
        }
        if (id == 45) {
            return "DeviceInfo";
        }
        if (id == 46) {
            return "Flashlight";
        }
        if (id == 47) {
            return "TextEncoder";
        }
        if (id == 48) {
            return "AppInfo";
        }
        if (id == 49) {
            return "BrowserManager";
        }
        if (id == 50) {
            return "PhoneHelper";
        }
        if (id == 51) {
            return "StorageInfo";
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        int idInt = Integer.parseInt((String) componentId);

                        if (idInt == id) {
                            Object componentTypeName = component.get("typeName");

                            if (componentTypeName instanceof String) {
                                return (String) componentTypeName;
                            } else {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_at_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_at_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_at_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "";
    }

    /**
     * Called at {@link ComponentBean#getComponentName(Context, int)}.
     */
    //√ give id and return name
    public static String name(int id) {
        if (id == 36) {
            return "AsyncTask";
        }
        if (id == 37) {
            return "Clipboard";
        }
        if (id == 38) {
            return "Download";
        }
        if (id == 39) {
            return "Snackbar";
        }
        if (id == 40) {
            return "Network";
        }
        if (id == 41) {
            return "Battery";
        }
        if (id == 42) {
            return "Audio";
        }
        if (id == 43) {
            return "Share";
        }
        if (id == 44) {
            return "Screen";
        }
        if (id == 45) {
            return "Device Info";
        }
        if (id == 46) {
            return "Flashlight";
        }
        if (id == 47) {
            return "Text Encoder";
        }
        if (id == 48) {
            return "App Info";
        }
        if (id == 49) {
            return "Browser";
        }
        if (id == 50) {
            return "Phone";
        }
        if (id == 51) {
            return "Storage Info";
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        int idInt = Integer.parseInt((String) componentId);

                        if (idInt == id) {
                            Object componentName = component.get("name");

                            if (componentName instanceof String) {
                                return (String) componentName;
                            } else {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_name_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }
        return "component";
    }

    /**
     * Called at {@link ComponentBean#getIconResource(int)}.
     */
    //√ give id and return icon
    public static int icon(int id) {
        if (id == 36) {
            return R.drawable.ic_cycle_color_48dp;
        }
        if (id == 37) {
            return R.drawable.ic_mtrl_edittext;
        }
        if (id == 38) {
            return R.drawable.ic_mtrl_list;
        }
        if (id == 39) {
            return R.drawable.ic_mtrl_badge;
        }
        if (id == 40) {
            return R.drawable.ic_mtrl_refresh;
        }
        if (id == 41) {
            return R.drawable.ic_mtrl_time;
        }
        if (id == 42) {
            return R.drawable.ic_mtrl_star;
        }
        if (id == 43) {
            return R.drawable.ic_mtrl_login;
        }
        if (id == 44) {
            return R.drawable.ic_mtrl_rectangle;
        }
        if (id == 45) {
            return R.drawable.ic_mtrl_terminal;
        }
        if (id == 46) {
            return R.drawable.ic_mtrl_camera;
        }
        if (id == 47) {
            return R.drawable.ic_mtrl_password;
        }
        if (id == 48) {
            return R.drawable.ic_mtrl_tabs;
        }
        if (id == 49) {
            return R.drawable.ic_mtrl_login;
        }
        if (id == 50) {
            return R.drawable.ic_mtrl_edittext;
        }
        if (id == 51) {
            return R.drawable.ic_mtrl_list;
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object idObject = component.get("id");

                if (idObject instanceof String) {
                    try {
                        int componentId = Integer.parseInt((String) idObject);

                        if (componentId == id) {
                            Object iconObject = component.get("icon");

                            if (iconObject instanceof String) {
                                try {
                                    return OldResourceIdMapper.getDrawableFromOldResourceId(Integer.parseInt((String) iconObject));
                                } catch (NumberFormatException e) {
                                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_icon_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                    break;
                                }
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return R.drawable.color_new_96;
    }

    /**
     * @return Descriptions of Components, both built-in ones and Custom Components'
     */
    // give id and return description
    //goto ComponentAddActivity
    //remove lines: 2303 to 2307
    //call this method using v0 as id and move result to v0
    public static String description(int id) {
        int componentBeanDescriptionResId = ComponentBean.getDescStrResource(id);
        if (componentBeanDescriptionResId != 0) {
            return SketchApplication.getContext().getString(componentBeanDescriptionResId);
        } else {
            return description2(id);
        }
    }

    /**
     * @return Component description of a Custom Component
     */
    public static String description2(int id) {
        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        int idInt = Integer.parseInt((String) componentId);

                        if (idInt == id) {
                            Object componentDescription = component.get("description");

                            if (componentDescription instanceof String) {
                                return (String) component.get("description");
                            } else {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_description_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "new component";
    }

    /**
     * Called at {@link ComponentBean#getComponentDocsUrlByTypeName(int)}.
     */
    // √give id and return docs url
    public static String docs(int id) {
        if (id != 36) {
            for (int i = 0; i < cachedCustomComponents.size(); i++) {
                HashMap<String, Object> component = cachedCustomComponents.get(i);
                if (component != null) {
                    Object componentId = component.get("id");
                    if (componentId instanceof String) {
                        try {
                            int componentIdInteger = Integer.parseInt((String) componentId);

                            if (componentIdInteger == id) {
                                Object componentUrl = component.get("url");

                                if (componentUrl instanceof String) {
                                    return (String) componentUrl;
                                } else {
                                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_url_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                    break;
                                }
                            }
                        } catch (NumberFormatException e) {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                        }
                    } else {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
                }
            }
        }

        return "";
    }

    /**
     * Called at {@link ComponentBean#buildClassInfo()}.
     */
    public static String getBuildClassById(int id) {
        if (id == 36) {
            return "AsyncTask";
        }
        if (id == 37) {
            return "ClipboardManager";
        }
        if (id == 38) {
            return "DownloadManager";
        }
        if (id == 39) {
            return "Snackbar";
        }
        if (id == 40) {
            return "ConnectivityManager";
        }
        if (id == 41) {
            return "BatteryManager";
        }
        if (id == 42) {
            return "AudioManager";
        }
        if (id == 43) {
            return "ShareManager";
        }
        if (id == 44) {
            return "ScreenManager";
        }
        if (id == 45) {
            return "DeviceInfo";
        }
        if (id == 46) {
            return "Flashlight";
        }
        if (id == 47) {
            return "TextEncoder";
        }
        if (id == 48) {
            return "AppInfo";
        }
        if (id == 49) {
            return "BrowserManager";
        }
        if (id == 50) {
            return "PhoneHelper";
        }
        if (id == 51) {
            return "StorageInfo";
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        int componentIdInteger = Integer.parseInt((String) componentId);

                        if (componentIdInteger == id) {
                            Object componentBuildClass = component.get("buildClass");

                            if (componentBuildClass instanceof String) {
                                return (String) componentBuildClass;
                            } else {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_build_class_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "";
    }

    // mod •••••••••••••••••••••••••••••••

    /**
     * Adds Custom Components to available Components section.
     * Used at {@link com.besome.sketch.editor.component.AddComponentBottomSheet#onCreate(Bundle)}.
     */
    // √ add components to sk
    //structure : list.add(new ComponentBean(27));
    public static void add(ArrayList<ComponentBean> list) {
        list.add(new ComponentBean(36));
        list.add(new ComponentBean(37));
        list.add(new ComponentBean(38));
        list.add(new ComponentBean(39));
        list.add(new ComponentBean(40));
        list.add(new ComponentBean(41));
        list.add(new ComponentBean(42));
        list.add(new ComponentBean(43));
        list.add(new ComponentBean(44));
        list.add(new ComponentBean(45));
        list.add(new ComponentBean(46));
        list.add(new ComponentBean(47));
        list.add(new ComponentBean(48));
        list.add(new ComponentBean(49));
        list.add(new ComponentBean(50));
        list.add(new ComponentBean(51));

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        list.add(new ComponentBean(Integer.parseInt((String) componentId)));
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }
    }

    /**
     * @param id The Custom Component's ID
     * @return The Custom Component's {@code typeName}, or "#" for AsyncTask
     */
    public static String getTypeName(int id) {
        if (id == 36 || id == 37 || id == 38 || id == 39 || id == 40 || id == 41 || id == 42 || id == 43 || id == 44 || id == 45 || id == 46 || id == 47 || id == 48 || id == 49 || id == 50 || id == 51) {
            return "#";
        }

        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentId = component.get("id");

                if (componentId instanceof String) {
                    try {
                        int componentIdInteger = Integer.parseInt((String) componentId);

                        if (componentIdInteger == id) {
                            Object componentTypeName = component.get("typeName");

                            if (componentTypeName instanceof String) {
                                return (String) componentTypeName;
                            } else {
                                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_id_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "";
    }

    /**
     * @param componentTypeName The Custom Component's {@code typeName}
     * @return The Custom Component's {@code varName}
     */
    public static String getVarName(String componentTypeName) {
        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object typeName = component.get("typeName");

                if (typeName instanceof String) {
                    if (componentTypeName.equals(typeName)) {
                        Object varName = component.get("varName");

                        if (varName instanceof String componentVarName) {
                            return componentVarName;
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_variable_name_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return componentTypeName;
    }

    /**
     * @param name The desired Custom Component's <code>typeName</code>
     * @return A Custom Component's <code>class</code>
     */
    @NonNull
    public static String getClassByTypeName(@NonNull String name) {
        if (name.equals("AsyncTask")) {
            return "Component.AsyncTask";
        }
        if (name.equals("ClipboardManager")) {
            return "Component.ClipboardManager";
        }
        if (name.equals("DownloadManager")) {
            return "Component.DownloadManager";
        }
        if (name.equals("Snackbar")) {
            return "Component.Snackbar";
        }
        if (name.equals("ConnectivityManager")) {
            return "Component.ConnectivityManager";
        }
        if (name.equals("BatteryManager")) {
            return "Component.BatteryManager";
        }
        if (name.equals("AudioManager")) {
            return "Component.AudioManager";
        }
        if (name.equals("ShareManager")) {
            return "Component.ShareManager";
        }
        if (name.equals("ScreenManager")) {
            return "Component.ScreenManager";
        }
        if (name.equals("DeviceInfo")) {
            return "Component.DeviceInfo";
        }
        if (name.equals("Flashlight")) {
            return "Component.Flashlight";
        }
        if (name.equals("TextEncoder")) {
            return "Component.TextEncoder";
        }
        if (name.equals("AppInfo")) {
            return "Component.AppInfo";
        }
        if (name.equals("BrowserManager")) {
            return "Component.BrowserManager";
        }
        if (name.equals("PhoneHelper")) {
            return "Component.PhoneHelper";
        }
        if (name.equals("StorageInfo")) {
            return "Component.StorageInfo";
        }

        for (int i = 0, customComponentsSize = cachedCustomComponents.size(); i < customComponentsSize; i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentTypeName = component.get("typeName");

                if (componentTypeName instanceof String) {
                    if (name.equals(componentTypeName)) {
                        Object componentClass = component.get("class");

                        if (componentClass instanceof String) {
                            return (String) componentClass;
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_class_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                            break;
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_for_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "Component";
    }

    /**
     * Used at {@link Lx#a(String, String, Lx.AccessModifier, String...)}
     * to get Custom Components' fields.
     *
     * @param name    The Custom Component's {@code typeName}
     * @param code    The existing code
     * @param varName The Custom Component's variable name
     * @return The code with additional variables if any
     */
    public static String extraVar(String name, String code, String varName) {
        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentTypeName = component.get("typeName");

                if (componentTypeName instanceof String) {
                    if (name.equals(componentTypeName)) {
                        Object componentAdditionalVar = component.get("additionalVar");

                        if (componentAdditionalVar instanceof String addVar) {
                            if (TextUtils.isEmpty(addVar)) {
                                return code;
                            } else {
                                return code + "\r\n" +
                                        addVar.replace("###", varName).
                                                replace("$name", varName).
                                                replace("$Name", capitalize(varName)).
                                                replace("$NAME", varName.toUpperCase(Locale.ROOT));
                            }
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_additional_variable_entry_at_custom_component, i + 1), Toast.LENGTH_LONG);
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_at_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return code;
    }

    /**
     * @param name    The Custom Component's {@code typeName}
     * @param varName The Custom Component's variable name
     * @return The code to define additional variables
     */
    public static String defineExtraVar(String name, String varName) {
        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentTypeName = component.get("typeName");

                if (componentTypeName instanceof String) {
                    if (name.equals(componentTypeName)) {
                        Object componentDefineAdditionalVar = component.get("defineAdditionalVar");

                        if (componentDefineAdditionalVar instanceof String defAddVar) {
                            if (TextUtils.isEmpty(defAddVar)) {
                                break;
                            } else {
                                return defAddVar.replace("###", varName).
                                        replace("$name", varName).
                                        replace("$Name", capitalize(varName)).
                                        replace("$NAME", varName.toUpperCase(Locale.ROOT));
                            }
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_additional_variable_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_in_custom_component, i + 1));
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }

        return "";
    }

    /**
     * @param name      The Custom Component's {@code typeName}
     * @param arrayList The list to add imports to
     */
    public static void getImports(String name, ArrayList<String> arrayList) {
        for (int i = 0; i < cachedCustomComponents.size(); i++) {
            HashMap<String, Object> component = cachedCustomComponents.get(i);
            if (component != null) {
                Object componentTypeName = component.get("typeName");

                if (componentTypeName instanceof String) {
                    if (name.equals(componentTypeName)) {
                        Object componentImports = component.get("imports");

                        if (componentImports instanceof String componentImportsString) {
                            String[] componentImportsArray = componentImportsString.split("\n");
                            arrayList.addAll(Arrays.asList(componentImportsArray));
                        } else {
                            SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_imports_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                            break;
                        }
                    }
                } else {
                    SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_type_name_entry_in_custom_component, i + 1), Toast.LENGTH_LONG);
                }
            } else {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_invalid_null_custom_component_at_position, i));
            }
        }
    }

    public static String getPath() {
        return FileUtil.getExternalStorageDir().concat("/.sketchware/data/system/component.json");
    }

    /**
     * @return List of Custom Components. Will never return null, but will warn the user about
     * an invalid Custom Components JSON file.
     */
    private static ArrayList<HashMap<String, Object>> readCustomComponents() {
        ArrayList<HashMap<String, Object>> data;
        if (FileUtil.isExistFile(getPath())) {
            try {
                data = new Gson().fromJson(FileUtil.readFile(getPath()), Helper.TYPE_MAP_LIST);
            } catch (Exception e) {
                data = new ArrayList<>();
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_couldnt_read_custom_components_file, e.getMessage()));
            }
            if (data == null) {
                SketchwareUtil.toastError(Helper.getResString(R.string.components_manager_found_invalid_custom_components_file));
                data = new ArrayList<>();
            }
        } else {
            data = new ArrayList<>();
        }

        return data;
    }

    public static void refreshCachedCustomComponents() {
        cachedCustomComponents = readCustomComponents();
    }

    public static boolean isValidComponent(Map<String, Object> map) {
        return map.containsKey("name")
                && map.containsKey("id")
                && map.containsKey("icon")
                && map.containsKey("varName")
                && map.containsKey("typeName")
                && map.containsKey("buildClass")
                && map.containsKey("class")
                && map.containsKey("description")
                && map.containsKey("url")
                && map.containsKey("additionalVar")
                && map.containsKey("defineAdditionalVar")
                && map.containsKey("imports");
    }

    public static boolean isValidComponentList(List<? extends Map<String, Object>> list) {
        for (Map<String, Object> map : list) {
            if (!isValidComponent(map)) {
                return false;
            }
        }
        return true;
    }

    public static Pair<Optional<String>, List<HashMap<String, Object>>> readComponents(String filePath) {
        String content = FileUtil.readFile(filePath);
        if (content.isEmpty() || content.equals("[]")) {
            return new Pair<>(Optional.of(Helper.getResString(R.string.common_message_selected_file_empty)), Collections.emptyList());
        }

        var components = new Gson().fromJson(content, Helper.TYPE_MAP_LIST);
        if (components == null || components.isEmpty() || !isValidComponentList(components)) {
            return new Pair<>(Optional.of(Helper.getResString(R.string.message_dialog_invalid_json)), Collections.emptyList());
        }

        return new Pair<>(Optional.empty(), components);
    }
}
