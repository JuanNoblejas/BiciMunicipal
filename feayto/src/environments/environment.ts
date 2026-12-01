export const environment = {
  production: false,
  beusuUrl: 'http://localhost:8080',
  
  bealquileresUrl: 'http://localhost:8081/api',
  simuladorUrl: 'http://localhost:8082',
  // WebSocket del mapa de bealquileres (caso de uso Consultar mapa, RT-LOC-02).
  bealquileresWsUrl: 'ws://localhost:8081/wsMapa',
  // Clave PUBLICABLE de Stripe (libro, Figura 660): puede ir en el frontend.
  // La clave secreta solo la tiene beusu.
  stripePublicKey: 'pk_test_51UcaMTDUJSsWezerfwNcuOJTkjO892AUgjRYQ1liH9NA1JBJzgUQfkQOtWzVzbicL2gFjnDTyq0qBBjeRmvwRn3300ZIO87qJq'
};