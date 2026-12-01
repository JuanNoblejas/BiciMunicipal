// Direcciones de los backends que usa feusu, el frontend del ciudadano.
export const environment = {
  production: false,
  beusuUrl: 'http://localhost:8080',
  bealquileresUrl: 'http://localhost:8081/api',
  // Clave PUBLICABLE de Stripe (libro, Figura 660): puede ir en el frontend.
  // La clave secreta solo la tiene beusu.
  stripePublicKey: 'pk_test_51UcaMTDUJSsWezerfwNcuOJTkjO892AUgjRYQ1liH9NA1JBJzgUQfkQOtWzVzbicL2gFjnDTyq0qBBjeRmvwRn3300ZIO87qJq'
};
