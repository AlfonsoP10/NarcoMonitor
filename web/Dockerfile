FROM nginx:stable-alpine
COPY nginx.conf /etc/nginx/nginx.conf
COPY build/web/ /usr/share/nginx/html/
USER nginx
EXPOSE 8080
ENTRYPOINT ["nginx"]
CMD ["-g", "daemon off;"]
