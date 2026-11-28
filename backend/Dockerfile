FROM node:24-bookworm-slim
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --no-audit --no-fund
COPY --chown=node:node src ./src
RUN mkdir -p /tls && chmod 755 /tls
COPY --chmod=644 ca.crt /tls/ca.crt
USER node
EXPOSE 3000
CMD ["node", "src/server.js"]
