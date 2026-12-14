# DocMind Kyvora — Relay Sunucusu (Docker)
# Kurulum:  docker build -t kyvora-relay . && docker run -d -p 8787:8787 --name kyvora kyvora-relay
FROM node:20-alpine

WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --ignore-scripts --silent

COPY server.js ./

# ONEMLI: hicbir hacim (volume) baglamayin. Tum veri RAM'de yasar.
ENV PORT=8787 HOST=0.0.0.0 NODE_ENV=production
EXPOSE 8787

# Bellek siniri: konteyner oldurulurse tum odalar ve mesajlar yok olur (tasarim geregi)
HEALTHCHECK --interval=30s --timeout=3s \
  CMD wget -qO- http://127.0.0.1:8787/health || exit 1

CMD ["node", "server.js"]
