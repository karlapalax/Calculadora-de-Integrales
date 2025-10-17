public class app {
    public static void main(String[] args) {
        DisCalculadora vista = new DisCalculadora();
        CalculadoraController controller = new CalculadoraController(vista);

        vista.getB0().addActionListener(controller);
        vista.getB1().addActionListener(controller);
        vista.getB2().addActionListener(controller);
        vista.getB3().addActionListener(controller);
        vista.getB4().addActionListener(controller);
        vista.getB5().addActionListener(controller);
        vista.getB6().addActionListener(controller);
        vista.getB7().addActionListener(controller);
        vista.getB8().addActionListener(controller);
        vista.getB9().addActionListener(controller);

        vista.getMas().addActionListener(controller);
        vista.getMenos().addActionListener(controller);
        vista.getMultiplicar().addActionListener(controller);
        vista.getDivision().addActionListener(controller);
        vista.getCalcular().addActionListener(controller);

        vista.getDerivada().addActionListener(controller);
        vista.getIndefinida().addActionListener(controller);
        vista.getDefinida().addActionListener(controller);
        vista.getBx().addActionListener(controller);
        vista.getpotenciacion().addActionListener(controller);
        vista.getBorrar().addActionListener(controller);

        // ✅ AGREGADOS NUEVOS BOTONES
        vista.getSin().addActionListener(controller);
        vista.getCos().addActionListener(controller);
        vista.getTan().addActionListener(controller);
        vista.getLn().addActionListener(controller);
        vista.gety().addActionListener(controller);

        vista.setVisible(true);
    }
}

