// Lets real time pass while the app plays in the background. Env: SECONDS.
const end = Date.now() + Number(SECONDS) * 1000
while (Date.now() < end) {}
