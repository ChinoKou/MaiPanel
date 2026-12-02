import ast
import copy
import dataclasses
import importlib
import inspect
import json
import os
from pathlib import Path

from fastapi import FastAPI, routing
from starlette.routing import Mount, WebSocketRoute


def _try_import(module_name):
    try:
        return importlib.import_module(module_name)
    except Exception:
        return None


def _extract_str_comparisons(func_node, variable_name):
    values = set()
    for node in ast.walk(func_node):
        if not isinstance(node, ast.Compare) or len(node.ops) != 1 or len(node.comparators) != 1:
            continue
        op = node.ops[0]
        left = node.left
        right = node.comparators[0]
        if isinstance(op, ast.Eq):
            if isinstance(left, ast.Name) and left.id == variable_name and isinstance(right, ast.Constant) and isinstance(right.value, str):
                values.add(right.value)
            elif isinstance(right, ast.Name) and right.id == variable_name and isinstance(left, ast.Constant) and isinstance(left.value, str):
                values.add(left.value)
        elif isinstance(op, ast.NotEq):
            if isinstance(left, ast.Name) and left.id == variable_name and isinstance(right, ast.Constant) and isinstance(right.value, str):
                values.add(right.value)
            elif isinstance(right, ast.Name) and right.id == variable_name and isinstance(left, ast.Constant) and isinstance(left.value, str):
                values.add(left.value)
    return sorted(values)


def _export_reasoning_facts():
    result = {}
    context_item_mod = _try_import("src.llm_models.payload_content.context_item")
    if context_item_mod is not None:
        result["contextItemSchemaVersion"] = getattr(context_item_mod, "CONTEXT_ITEM_SCHEMA_VERSION", None)
        result["providerReplaySchemaVersion"] = getattr(context_item_mod, "PROVIDER_REPLAY_SCHEMA_VERSION", None)
        formats = getattr(context_item_mod, "SUPPORTED_IMAGE_FORMATS", None)
        if formats is not None:
            result["supportedImageFormats"] = list(formats)
        role_enum = getattr(context_item_mod, "RoleType", None)
        if role_enum is not None:
            result["roleTypes"] = [member.value for member in role_enum]
        dataclass_fields = {}
        for name, obj in inspect.getmembers(context_item_mod, inspect.isclass):
            if obj.__module__ == context_item_mod.__name__ and dataclasses.is_dataclass(obj):
                dataclass_fields[name] = sorted(field.name for field in dataclasses.fields(obj))
        result["contextItemTypes"] = dict(sorted(dataclass_fields.items()))
    else:
        result["contextItemModuleMissing"] = True

    preview_mod = _try_import("src.maisaka.display.prompt_preview_logger")
    if preview_mod is not None:
        logger_cls = getattr(preview_mod, "PromptPreviewLogger", None)
        if logger_cls is not None:
            result["promptPreviewIndexSchemaVersion"] = getattr(logger_cls, "_INDEX_SCHEMA_VERSION", None)

    reasoning_router_mod = _try_import("src.webui.routers.reasoning_process")
    if reasoning_router_mod is not None:
        allowed_suffixes = getattr(reasoning_router_mod, "ALLOWED_SUFFIXES", None)
        if allowed_suffixes is not None:
            result["allowedSuffixes"] = sorted(str(item) for item in allowed_suffixes)
        all_group = getattr(reasoning_router_mod, "ALL_GROUP_SESSIONS", None)
        if all_group is not None:
            result["allGroupSessions"] = str(all_group)
        window_ms = getattr(reasoning_router_mod, "TOOL_CALL_RECORD_WINDOW_MS", None)
        if window_ms is not None:
            result["toolCallRecordWindowMs"] = int(window_ms)

    return dict(sorted(result.items()))


def _export_websocket_facts():
    result = {}
    planner_delta_mod = _try_import("src.maisaka.monitor.planner_delta")
    if planner_delta_mod is not None:
        delta_facts = {}
        max_bases = getattr(planner_delta_mod, "MAX_PLANNER_BASES", None)
        if max_bases is not None:
            delta_facts["maxPlannerBases"] = int(max_bases)
        planner_events = getattr(planner_delta_mod, "PLANNER_EVENTS", None)
        if planner_events is not None:
            delta_facts["plannerEvents"] = sorted(str(item) for item in planner_events)
        identity_fields = getattr(planner_delta_mod, "IDENTITY_FIELDS", None)
        if identity_fields is not None:
            delta_facts["identityFields"] = sorted(str(item) for item in identity_fields)
        result["plannerDelta"] = dict(sorted(delta_facts.items()))

    unified_mod = _try_import("src.webui.routers.websocket.unified")
    if unified_mod is not None:
        try:
            tree = ast.parse(inspect.getsource(unified_mod))
            functions = {
                node.name: node
                for node in tree.body
                if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef))
            }
            if "handle_client_message" in functions:
                result["operations"] = _extract_str_comparisons(functions["handle_client_message"], "operation")
            if "_handle_subscribe" in functions:
                result["subscriptionDomains"] = _extract_str_comparisons(functions["_handle_subscribe"], "domain")
            if "_handle_call" in functions:
                call_domains = _extract_str_comparisons(functions["_handle_call"], "domain")
                result["callDomains"] = call_domains
                call_methods = {}
                for domain in call_domains:
                    handler = functions.get(f"_handle_{domain}_call")
                    if handler is not None:
                        call_methods[domain] = _extract_str_comparisons(handler, "method")
                result["callMethods"] = dict(sorted(call_methods.items()))
        except Exception:
            result["unifiedAstParseFailed"] = True
    else:
        result["unifiedModuleMissing"] = True

    return dict(sorted(result.items()))


def _export_chat_serializer_facts():
    result = {}
    serializers_mod = _try_import("src.webui.routers.chat.serializers")
    if serializers_mod is None:
        return {"serializersModuleMissing": True}
    try:
        tree = ast.parse(inspect.getsource(serializers_mod))
        functions = {}
        for node in tree.body:
            if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
                continue
            if node.name.startswith("_"):
                continue
            returned_keys = set()
            for child in ast.walk(node):
                if isinstance(child, ast.Return) and isinstance(child.value, ast.Dict):
                    for key in child.value.keys:
                        if isinstance(key, ast.Constant) and isinstance(key.value, str):
                            returned_keys.add(key.value)
            entry = {"parameters": [arg.arg for arg in node.args.args]}
            if returned_keys:
                entry["returnedKeys"] = sorted(returned_keys)
            functions[node.name] = entry
        result["serializers"] = dict(sorted(functions.items()))
    except Exception:
        result["serializersAstParseFailed"] = True
    return result


def export_protocol_facts():
    return {
        "chat": _export_chat_serializer_facts(),
        "reasoning": _export_reasoning_facts(),
        "websocket": _export_websocket_facts(),
    }


def export(application, prefix=""):
    schema = copy.deepcopy(application.openapi())
    for operations in schema.get("paths", {}).values():
        for operation in operations.values():
            if isinstance(operation, dict):
                operation.pop("operationId", None)
    entries = []
    documents = [{"prefix": prefix, "schema": schema}]
    routes = application.routes
    if hasattr(routing, "iter_route_contexts"):
        routes = routing.iter_route_contexts(routes)
    for route in routes:
        original = getattr(route, "original_route", route)
        if isinstance(original, Mount):
            child = original.app
            while not isinstance(child, FastAPI) and hasattr(child, "app"):
                child = child.app
            if isinstance(child, FastAPI):
                children, schemas = export(child, prefix + route.path)
                entries.extend(children)
                documents.extend(schemas)
            continue
        module = getattr(route.endpoint, "__module__", "")
        if module == "fastapi.applications":
            continue
        methods = ["WEBSOCKET"] if isinstance(original, WebSocketRoute) else sorted(route.methods)
        for method in methods:
            entries.append({"method": method, "path": prefix + route.path, "module": module})
    return entries, documents


original_call = FastAPI.__call__
destination = Path(os.environ["MAIPANEL_ROUTE_EXPORT"])


async def capture(application, scope, receive, send):
    if scope["type"] == "http" and scope["path"] == "/api/webui/health" and not destination.exists():
        routes, documents = export(application)
        protocol_facts = export_protocol_facts()
        temporary = destination.with_suffix(".part")
        temporary.write_text(
            json.dumps({"routes": routes, "documents": documents, "protocolFacts": protocol_facts}),
            encoding="utf-8",
        )
        temporary.replace(destination)
    return await original_call(application, scope, receive, send)


FastAPI.__call__ = capture
