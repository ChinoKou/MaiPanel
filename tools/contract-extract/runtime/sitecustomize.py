import os
import site

venv_site_packages = os.environ.get("MAIPANEL_VENV_SITE_PACKAGES")
if venv_site_packages and os.path.isdir(venv_site_packages):
    site.addsitedir(venv_site_packages)

if "MAIPANEL_ROUTE_EXPORT" in os.environ:
    import export_routes
