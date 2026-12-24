const trackingDb = db.getSiblingDB("logitrack_tracking");
const password = process.env.MONGO_TRACKING_PASSWORD;

if (!password || !/^[A-Za-z0-9_-]+$/.test(password)) {
    throw new Error("Use somente letras ASCII, numeros, hifen e sublinhado na senha de rastreamento.");
}

trackingDb.createUser({
    user: "logitrack_tracking_app",
    pwd: password,
    roles: [{ role: "readWrite", db: trackingDb.getName() }]
});
