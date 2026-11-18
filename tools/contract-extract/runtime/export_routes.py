import copy
import json
import os
from pathlib import Path

from fastapi import FastAPI, routing
from starlette.routing import Mount, WebSocketRoute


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
        temporary = destination.with_suffix(".part")
        temporary.write_text(json.dumps({"routes": routes, "documents": documents}), encoding="utf-8")
        temporary.replace(destination)
    return await original_call(application, scope, receive, send)


FastAPI.__call__ = capture
