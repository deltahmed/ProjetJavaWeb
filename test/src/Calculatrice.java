// classe Métier
public class Calculatrice {
public int add(int x,int y) {
	return x+y;
}
public double division_1(double a, double b) 
{ if (b == 0) { 
	throw new 
	IllegalArgumentException("Division par zéro"); } 
return a / b; }

public int division_2(int x,int y) {
	if (y == 0) {
		throw new IllegalArgumentException("Division par zéro");
	}
	return x/y;
}

public double racine(int x) {
	return Math.sqrt(x);
}
}
