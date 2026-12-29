FROM oven/bun:1

WORKDIR /workspace

COPY Frontend/UI/package.json Frontend/UI/bun.lock* ./Frontend/UI/
COPY Backend/sdk-vite-jsx ./Backend/sdk-vite-jsx

WORKDIR /workspace/Frontend/UI
RUN bun install

COPY Frontend/UI .

EXPOSE 5173

CMD ["bun", "run", "dev", "--host", "0.0.0.0"]
