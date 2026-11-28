# The UI: the page of frontend/ (./gradlew :frontend:jsBrowserDistribution, a part of `build`) on nginx, which also
# proxies /api/ to the app. An image of its own, so the UI is deployed apart from the app
FROM nginx:1.30.8-alpine

COPY docker/ui/nginx.conf /etc/nginx/conf.d/default.conf
COPY frontend/build/dist/js/productionExecutable/ /usr/share/nginx/html/
